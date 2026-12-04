package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.service.MovimentacaoFiatService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class MovimentacoesFiatController implements TelaController {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm[:ss]")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter EXIBICAO = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss");
    private static final DateTimeFormatter HORA_COMPLETA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Filtros SEM_FILTROS = new Filtros(null, null, null);
    private static final Executor PERSISTENCIA = Executors.newSingleThreadExecutor(acao -> {
        Thread thread = new Thread(acao, "movimentacoes-fiat-ui");
        thread.setDaemon(true);
        return thread;
    });

    @FXML private ScrollPane rolagem;
    @FXML private VBox formulario;
    @FXML private GridPane resumo, camposRegistro, camposFiltro;
    @FXML private ComboBox<NaturezaMovimentacao> seletorNatureza;
    @FXML private ComboBox<String> filtroTipo;
    @FXML private TextField campoValor, campoData, campoHora, filtroInicio, filtroFim;
    @FXML private Button botaoNova, botaoSalvar, botaoRecarregar;
    @FXML private Label tituloResumo, escopoResumo, tituloAportes, tituloRetiradas, tituloLiquido;
    @FXML private Label totalAportes, totalRetiradas, saldoLiquido, estadoHistorico, retornoFormulario, retornoFiltros;
    @FXML private TableView<MovimentacaoFiat> tabelaMovimentacoes;
    @FXML private TableColumn<MovimentacaoFiat, String> colunaNatureza, colunaValor, colunaDataHora;
    @FXML private TableColumn<MovimentacaoFiat, MovimentacaoFiat> colunaAcoes;

    private AplicacaoController aplicacao;
    private ContextoAplicacao contexto;
    private MovimentacaoFiatService service;
    private Long perfil;
    private boolean ocupado;
    private boolean erroValidacaoFormulario;
    private List<MovimentacaoFiat> registros;
    private Filtros filtros = SEM_FILTROS;

    @FXML public void initialize() {
        botaoNova.setGraphic(Icone.ADICIONAR.criar());
        botaoRecarregar.setGraphic(Icone.ATUALIZAR.criar());
        tituloAportes.setGraphic(Icone.CARTEIRA.criar());
        tituloRetiradas.setGraphic(Icone.TRANSACOES.criar());
        tituloLiquido.setGraphic(Icone.FIAT.criar());
        seletorNatureza.getItems().setAll(NaturezaMovimentacao.values());
        filtroTipo.getItems().setAll("Todos os tipos", "Aportes", "Retiradas");
        filtroTipo.getSelectionModel().selectFirst();
        colunaNatureza.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getNatureza().name()));
        Indicadores.usarEm(colunaNatureza);
        colunaValor.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(reais(c.getValue().getValor())));
        colunaDataHora.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(EXIBICAO.format(c.getValue().getDataHora())));
        colunaDataHora.getStyleClass().add("fiat-data");
        colunaAcoes.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colunaAcoes.setCellFactory(c -> criarAcoes());
        tabelaMovimentacoes.widthProperty().addListener((p, a, largura) -> ajustarColunas(largura.doubleValue()));
        rolagem.viewportBoundsProperty().addListener((p, a, limites) -> ajustarLayout(limites.getWidth()));
        ajustarLayout(0);
        associarRotulos(camposRegistro, seletorNatureza, campoValor, campoData, campoHora);
        associarRotulos(camposFiltro, filtroTipo, filtroInicio, filtroFim);
        recolherQuandoVazio(retornoFormulario);
        recolherQuandoVazio(retornoFiltros);
        seletorNatureza.valueProperty().addListener((p, a, v) -> atualizarValidacaoFormulario());
        campoValor.textProperty().addListener((p, a, v) -> atualizarValidacaoFormulario());
        campoData.textProperty().addListener((p, a, v) -> atualizarValidacaoFormulario());
        campoHora.textProperty().addListener((p, a, v) -> atualizarValidacaoFormulario());
        tabelaMovimentacoes.prefHeightProperty().bind(javafx.beans.binding.Bindings.when(
                javafx.beans.binding.Bindings.isEmpty(tabelaMovimentacoes.getItems())).then(112).otherwise(300));
        limparFormulario();
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
        contexto = aplicacao.getContexto();
        service = contexto.getMovimentacaoFiatService();
    }

    @Override public void aoAbrir() {
        perfil = contexto.getUsuarioAtivo().getId();
        carregar();
    }

    @FXML private void aoNova() {
        rolagem.applyCss();
        rolagem.layout();
        double alturaRolavel = rolagem.getContent().getLayoutBounds().getHeight() - rolagem.getViewportBounds().getHeight();
        if (alturaRolavel > 0) rolagem.setVvalue(Math.min(1, formulario.getLayoutY() / alturaRolavel));
        campoValor.requestFocus();
    }

    @FXML private void aoRecarregar() {
        carregar();
    }

    @FXML private void aoFiltrar() {
        if (!ativo() || ocupado) return;
        try {
            NaturezaMovimentacao tipo = switch (filtroTipo.getSelectionModel().getSelectedIndex()) {
                case 1 -> NaturezaMovimentacao.APORTE;
                case 2 -> NaturezaMovimentacao.RETIRADA;
                default -> null;
            };
            LocalDate inicio = filtroInicio.getText().isBlank() ? null : lerDia(filtroInicio.getText());
            LocalDate fim = filtroFim.getText().isBlank() ? null : lerDia(filtroFim.getText());
            filtros = new Filtros(tipo, inicio, fim);
            retornoFiltros.setText("");
            exibir();
        } catch (IllegalArgumentException erro) {
            retornoFiltros.setText(erro.getMessage());
        }
    }

    @FXML private void aoLimparFiltros() {
        filtroInicio.clear();
        filtroFim.clear();
        filtroTipo.getSelectionModel().selectFirst();
        aoFiltrar();
    }

    private void carregar() {
        if (!ativo() || ocupado) return;
        Long usuarioId = perfil;
        registros = null;
        estadoHistorico.setText("Carregando movimentações…");
        exibir();
        executar(() -> service.listar(usuarioId, null, null, null).stream()
                        .sorted(Comparator.comparing(MovimentacaoFiat::getDataHora)
                                .thenComparing(MovimentacaoFiat::getId).reversed()).toList(),
                lista -> {
                    registros = lista;
                    exibir();
                }, () -> {
                    estadoHistorico.setText("Não foi possível carregar os registros no PostgreSQL. Recarregue o histórico.");
                    exibir();
                });
    }

    private void exibir() {
        tituloResumo.setText(filtros.temPeriodo() ? "Resumo do período" : "Resumo financeiro");
        escopoResumo.setText(filtros.descricao());
        if (registros == null) {
            tabelaMovimentacoes.getItems().clear();
            totalAportes.setText("—");
            totalRetiradas.setText("—");
            saldoLiquido.setText("—");
            return;
        }
        Resultado resultado = resumir(registros, filtros);
        totalAportes.setText(reais(resultado.aportes()));
        totalRetiradas.setText(reais(resultado.retiradas()));
        saldoLiquido.setText(reais(resultado.aportes().subtract(resultado.retiradas())));
        tabelaMovimentacoes.getItems().setAll(resultado.historico());
        estadoHistorico.setText(registros.isEmpty() ? "Nenhuma movimentação cadastrada neste perfil."
                : "Nenhuma movimentação corresponde aos filtros aplicados.");
    }

    @FXML private void aoSalvar() {
        if (!ativo() || ocupado) return;
        Entrada entrada;
        try {
            entrada = lerFormulario();
        } catch (IllegalArgumentException erro) {
            erroValidacaoFormulario = true;
            retornoFormulario.setText(erro.getMessage());
            return;
        }
        erroValidacaoFormulario = false;
        retornoFormulario.setText("");
        Long usuarioId = perfil;
        executar(() -> service.inserir(usuarioId, entrada.valor(), entrada.tipo(), entrada.dataHora()), salva -> {
            limparFormulario();
            concluir("Movimentação registrada", salva);
        }, () -> retornoFormulario.setText("Não foi possível salvar a movimentação no PostgreSQL. Tente novamente."));
    }

    private Entrada lerFormulario() {
        NaturezaMovimentacao tipo = seletorNatureza.getValue();
        if (tipo == null) throw new IllegalArgumentException("Selecione o tipo de movimentação.");
        return new Entrada(tipo, lerValor(campoValor.getText()), lerDataHora(campoData.getText(), campoHora.getText()));
    }

    private void atualizarValidacaoFormulario() {
        if (!erroValidacaoFormulario) return;
        try {
            lerFormulario();
            erroValidacaoFormulario = false;
            retornoFormulario.setText("");
        } catch (IllegalArgumentException erro) {
            retornoFormulario.setText(erro.getMessage());
        }
    }

    private record Entrada(NaturezaMovimentacao tipo, BigDecimal valor, LocalDateTime dataHora) { }

    private TableCell<MovimentacaoFiat, MovimentacaoFiat> criarAcoes() {
        Button editar = new Button("Editar");
        editar.getStyleClass().addAll("btn-ghost", "botao-acao");
        Button remover = new Button("Remover");
        remover.getStyleClass().addAll("btn-ghost", "botao-acao");
        HBox botoes = new HBox(5, editar, remover);
        botoes.setAlignment(Pos.CENTER_RIGHT);
        return new TableCell<>() {
            @Override protected void updateItem(MovimentacaoFiat item, boolean vazio) {
                super.updateItem(item, vazio);
                setGraphic(vazio || item == null ? null : botoes);
                if (!vazio && item != null) {
                    editar.setOnAction(e -> editar(item));
                    remover.setOnAction(e -> confirmarRemocao(item));
                }
            }
        };
    }

    private void editar(MovimentacaoFiat registro) {
        if (!podeAlterar(registro)) return;
        ComboBox<NaturezaMovimentacao> tipo = new ComboBox<>();
        tipo.getItems().setAll(NaturezaMovimentacao.values());
        tipo.setValue(registro.getNatureza());
        tipo.setMaxWidth(Double.MAX_VALUE);
        TextField valor = new TextField(registro.getValor().toPlainString().replace('.', ','));
        VBox detalhes = new VBox(5, Modal.rotulo("Data e hora originais", "campo-rotulo"),
                Modal.rotulo(EXIBICAO.format(registro.getDataHora()), "texto-mudo"));
        VBox campos = new VBox(12, campo("Tipo", tipo), campo("Valor (R$)", valor), detalhes);
        Modal.formulario(rolagem.getScene().getWindow(), "Editar movimentação", null, campos,
                "Salvar alterações", false, null, resposta -> {
                    if (!podeAlterar(registro)) {
                        resposta.falhar("A movimentação não está disponível no perfil ativo.");
                        return;
                    }
                    BigDecimal novoValor;
                    try {
                        novoValor = lerValor(valor.getText());
                    } catch (IllegalArgumentException erro) {
                        resposta.falhar(erro.getMessage());
                        return;
                    }
                    NaturezaMovimentacao novoTipo = tipo.getValue();
                    executar(() -> service.alterar(registro.getId(), novoValor, novoTipo), salva -> {
                        resposta.concluir();
                        concluir("Movimentação atualizada", salva);
                    }, () -> resposta.falhar("Não foi possível atualizar a movimentação no PostgreSQL. Tente novamente."),
                            resposta::concluir);
                });
    }

    private void confirmarRemocao(MovimentacaoFiat registro) {
        if (!podeAlterar(registro)) return;
        VBox detalhes = new VBox(10, Indicadores.criar(registro.getNatureza()),
                Modal.rotulo(reais(registro.getValor()), "secao-titulo"),
                Modal.rotulo(EXIBICAO.format(registro.getDataHora()), "texto-mudo"),
                Modal.rotulo("A remoção afeta apenas este registro financeiro local e é permanente.", "modal-mensagem"));
        Modal.formulario(rolagem.getScene().getWindow(), "Remover movimentação", null, detalhes,
                "Remover movimentação", true, null, resposta -> {
                    if (!podeAlterar(registro)) {
                        resposta.falhar("A movimentação não está disponível no perfil ativo.");
                        return;
                    }
                    executar(() -> {
                        service.remover(registro.getId());
                        return registro;
                    }, removida -> {
                        resposta.concluir();
                        concluir("Movimentação removida", removida);
                    }, () -> resposta.falhar("Não foi possível remover a movimentação no PostgreSQL. Tente novamente."),
                            resposta::concluir);
                });
    }

    private void concluir(String titulo, MovimentacaoFiat registro) {
        aplicacao.notificacoes().mostrar(Notificacoes.Tipo.SUCESSO, titulo,
                registro.getNatureza().name() + " · " + reais(registro.getValor()));
        carregar();
    }

    private boolean podeAlterar(MovimentacaoFiat registro) {
        return ativo() && !ocupado && perfil.equals(registro.getUsuario().getId());
    }

    private boolean ativo() {
        var usuario = contexto == null ? null : contexto.getUsuarioAtivo();
        return usuario != null && perfil != null && perfil.equals(usuario.getId())
                && contexto == aplicacao.getContexto() && rolagem.getScene() != null;
    }

    private <T> void executar(Callable<T> operacao, Consumer<T> sucesso, Runnable falha) {
        executar(operacao, sucesso, falha, () -> {});
    }

    private <T> void executar(Callable<T> operacao, Consumer<T> sucesso, Runnable falha, Runnable descarte) {
        bloquear(true);
        Task<T> tarefa = new Task<>() {
            @Override protected T call() throws Exception {
                return operacao.call();
            }
        };
        tarefa.setOnSucceeded(evento -> {
            bloquear(false);
            if (ativo()) sucesso.accept(tarefa.getValue());
            else descarte.run();
        });
        tarefa.setOnFailed(evento -> {
            bloquear(false);
            if (ativo()) falha.run();
            else descarte.run();
        });
        PERSISTENCIA.execute(tarefa);
    }

    private void bloquear(boolean valor) {
        ocupado = valor;
        camposRegistro.setDisable(valor);
        camposFiltro.setDisable(valor);
        tabelaMovimentacoes.setDisable(valor);
        botaoNova.setDisable(valor);
        botaoSalvar.setText(valor ? "Aguarde…" : "Salvar");
    }

    private void limparFormulario() {
        erroValidacaoFormulario = false;
        seletorNatureza.setValue(NaturezaMovimentacao.APORTE);
        campoValor.clear();
        LocalDateTime agora = LocalDateTime.now();
        campoData.setText(DIA.format(agora));
        campoHora.setText(HORA_COMPLETA.format(agora));
    }

    private void ajustarLayout(double largura) {
        distribuir(resumo, largura >= 740 ? 3 : 1);
        distribuir(camposRegistro, largura >= 860 ? 5 : 2);
        distribuir(camposFiltro, largura >= 1000 ? 4 : 3);
        Node acoes = camposFiltro.getChildren().get(3);
        GridPane.setValignment(botaoSalvar, VPos.BOTTOM);
        GridPane.setValignment(acoes, VPos.BOTTOM);
        if (largura < 1000) GridPane.setColumnSpan(acoes, 3);
    }

    private static void distribuir(GridPane grade, int colunas) {
        for (int i = 0; i < grade.getChildren().size(); i++) {
            Node no = grade.getChildren().get(i);
            GridPane.setConstraints(no, i % colunas, i / colunas, 1, 1);
            GridPane.setHgrow(no, Priority.ALWAYS);
        }
    }

    private void ajustarColunas(double largura) {
        var colunas = tabelaMovimentacoes.getColumns();
        double extra = Math.max(0, largura - 20 - colunas.stream().mapToDouble(TableColumn::getMinWidth).sum());
        for (var coluna : colunas) {
            coluna.setPrefWidth(coluna.getMinWidth() + extra / colunas.size());
        }
    }

    private static VBox campo(String texto, Control controle) {
        Label rotulo = Modal.rotulo(texto, "campo-rotulo");
        rotulo.setLabelFor(controle);
        return new VBox(5, rotulo, controle);
    }

    private static void associarRotulos(GridPane grade, Control... controles) {
        for (int i = 0; i < controles.length; i++) {
            VBox grupo = (VBox) grade.getChildren().get(i);
            ((Label) grupo.getChildren().get(0)).setLabelFor(controles[i]);
        }
    }

    private static void recolherQuandoVazio(Label rotulo) {
        rotulo.managedProperty().bind(rotulo.textProperty().isNotEmpty());
        rotulo.visibleProperty().bind(rotulo.managedProperty());
    }

    static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(valor);
    }

    static BigDecimal lerValor(String texto) {
        String entrada = texto.strip();
        if (entrada.matches("[0-9]{1,3}(\\.[0-9]{3})+,[0-9]+")) {
            entrada = entrada.replace(".", "");
        }
        if (!entrada.matches("[0-9]+([,.][0-9]+)?")) {
            throw new IllegalArgumentException("Informe um valor em reais, como 1250,50.");
        }
        BigDecimal valor = new BigDecimal(entrada.replace(',', '.'));
        if (valor.signum() <= 0) throw new IllegalArgumentException("O valor deve ser maior que zero.");
        BigDecimal exato = valor.stripTrailingZeros();
        if (exato.scale() > 2 || exato.precision() - exato.scale() > 18) {
            throw new IllegalArgumentException("Use até 18 dígitos inteiros e duas casas decimais.");
        }
        return valor;
    }

    static LocalDate lerDia(String texto) {
        try {
            LocalDate dia = LocalDate.parse(texto.strip(), DIA);
            if (dia.getYear() > 0 && dia.getYear() <= 9999) return dia;
        } catch (DateTimeParseException ignorado) {
            // A mesma mensagem cobre formato e datas inexistentes.
        }
        throw new IllegalArgumentException("Informe uma data válida no formato dd/mm/aaaa.");
    }

    static LocalDateTime lerDataHora(String data, String hora) {
        LocalDate dia = lerDia(data);
        try {
            return LocalDateTime.of(dia, LocalTime.parse(hora.strip(), HORA));
        } catch (DateTimeParseException erro) {
            throw new IllegalArgumentException("Informe uma hora válida no formato HH:mm ou HH:mm:ss.");
        }
    }

    static Resultado resumir(List<MovimentacaoFiat> registros, Filtros filtros) {
        List<MovimentacaoFiat> periodo = registros.stream()
                .filter(registro -> filtros.inclui(registro.getDataHora().toLocalDate())).toList();
        var totais = periodo.stream().collect(Collectors.groupingBy(MovimentacaoFiat::getNatureza,
                Collectors.reducing(BigDecimal.ZERO, MovimentacaoFiat::getValor, BigDecimal::add)));
        List<MovimentacaoFiat> historico = filtros.tipo() == null ? periodo : periodo.stream()
                .filter(registro -> registro.getNatureza() == filtros.tipo()).toList();
        return new Resultado(totais.getOrDefault(NaturezaMovimentacao.APORTE, BigDecimal.ZERO),
                totais.getOrDefault(NaturezaMovimentacao.RETIRADA, BigDecimal.ZERO), historico);
    }

    record Resultado(BigDecimal aportes, BigDecimal retiradas, List<MovimentacaoFiat> historico) { }

    record Filtros(NaturezaMovimentacao tipo, LocalDate inicio, LocalDate fim) {
        Filtros {
            if (inicio != null && fim != null && inicio.isAfter(fim)) {
                throw new IllegalArgumentException("A data inicial deve ser anterior ou igual à data final.");
            }
        }

        boolean inclui(LocalDate data) {
            return (inicio == null || !data.isBefore(inicio)) && (fim == null || !data.isAfter(fim));
        }

        boolean temPeriodo() {
            return inicio != null || fim != null;
        }

        String descricao() {
            String periodo;
            if (inicio != null && fim != null) periodo = "De " + DIA.format(inicio) + " a " + DIA.format(fim);
            else if (inicio != null) periodo = "A partir de " + DIA.format(inicio);
            else if (fim != null) periodo = "Até " + DIA.format(fim);
            else periodo = "Todos os registros do perfil";
            return tipo == null ? periodo : periodo + " · Filtro de tipo aplicado ao histórico";
        }
    }
}
