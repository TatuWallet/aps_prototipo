package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class CarteirasController implements TelaController {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final PseudoClass SELECIONADA = PseudoClass.getPseudoClass("selecionada");

    @FXML private ScrollPane pagina, rolagemCarteiras;
    @FXML private GridPane colunas;
    @FXML private VBox lista, detalhes, snapshots;
    @FXML private Label resumo, estadoLista, apelido, endereco, tipo, valorOnChain, detalheOnChain, estadoHistorico;
    @FXML private Button atualizar, copiarEndereco, consultar;

    private final Button botaoNovo = new Button("Nova carteira");
    private final List<Carteira> carteiras = new ArrayList<>();
    private final Map<Long, Consulta> consultas = new HashMap<>();
    private AplicacaoController aplicacao;
    private ContextoAplicacao contexto;
    private Usuario perfil;
    private Carteira selecionada;
    private boolean telaRemovida;
    private boolean carregando;
    private boolean salvando;
    private boolean abrirCadastroAoCarregar;
    private long versaoHistorico;

    private record Consulta(BigDecimal valor, LocalDateTime horario, boolean carregando, String erro) { }

    @FXML
    private void initialize() {
        botaoNovo.setId("nova-carteira");
        botaoNovo.getStyleClass().add("btn-primary");
        botaoNovo.setGraphic(Icone.ADICIONAR.criar());
        botaoNovo.setOnAction(e -> abrirCarteira(null));
        atualizar.setGraphic(Icone.ATUALIZAR.criar());
        atualizar.setTooltip(new Tooltip("Atualizar carteiras e histórico"));
        copiarEndereco.setOnAction(e -> copiar(selecionada.getEndereco()));
        pagina.viewportBoundsProperty().addListener((obs, antes, depois) -> ajustarColunas(depois.getWidth()));
        pagina.sceneProperty().addListener((obs, antes, depois) -> {
            if (antes != null && depois == null) telaRemovida = true;
        });
        ajustarColunas(1000);
        mostrar(detalhes, false);
        mostrar(rolagemCarteiras, false);
    }

    private void ajustarColunas(double largura) {
        boolean empilhar = largura < 800;
        if (colunas.getColumnConstraints().size() == (empilhar ? 1 : 2)) return;
        ColumnConstraints esquerda = new ColumnConstraints();
        esquerda.setPercentWidth(empilhar ? 100 : 38);
        ColumnConstraints direita = new ColumnConstraints();
        direita.setPercentWidth(62);
        colunas.getColumnConstraints().setAll(esquerda);
        if (!empilhar) colunas.getColumnConstraints().add(direita);
        GridPane.setConstraints(detalhes, empilhar ? 0 : 1, empilhar ? 1 : 0);
        if (empilhar) rolagemCarteiras.setMaxHeight(245);
        else rolagemCarteiras.setMaxHeight(535);
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
        contexto = aplicacao.getContexto();
        perfil = contexto.getUsuarioAtivo();
    }

    void prepararCadastro() {
        abrirCadastroAoCarregar = true;
    }

    @Override
    public void aoAbrir() {
        aplicacao.definirAcoesCabecalho(botaoNovo);
        carregarCarteiras();
    }

    @FXML
    private void carregarCarteiras() {
        if (!telaAtual() || carregando) return;
        carregando = true;
        atualizar.setDisable(true);
        botaoNovo.setDisable(true);
        estado(estadoLista, "Carregando carteiras…", false);
        executar("listar", () -> contexto.getCarteiraService().listarPorUsuario(perfil.getId()), itens -> {
            carteiras.clear();
            carteiras.addAll(itens);
            atualizarLista(selecionada == null ? null : selecionada.getId(), true);
            finalizarCarregamento();
        }, erro -> {
            estado(estadoLista, Dialogos.mensagemDeErro(erro), true);
            finalizarCarregamento();
        });
    }

    private void finalizarCarregamento() {
        carregando = false;
        atualizar.setDisable(false);
        botaoNovo.setDisable(false);
        if (abrirCadastroAoCarregar) {
            abrirCadastroAoCarregar = false;
            abrirCarteira(null);
        }
    }

    private void atualizarLista(Long id, boolean recarregarHistorico) {
        Carteira escolha = carteiras.stream().filter(c -> c.getId().equals(id)).findFirst()
                .orElse(carteiras.isEmpty() ? null : carteiras.get(0));
        lista.getChildren().setAll(carteiras.stream().map(this::cartaoCarteira).toList());
        resumo.setText(carteiras.size() + (carteiras.size() == 1 ? " carteira" : " carteiras"));
        estado(estadoLista, carteiras.isEmpty() ? "Nenhuma carteira cadastrada." : "", false);
        mostrar(rolagemCarteiras, !carteiras.isEmpty());
        selecionar(escolha, recarregarHistorico);
    }

    private VBox cartaoCarteira(Carteira carteira) {
        Button escolher = botao(nome(carteira), "carteira-escolher");
        escolher.setTooltip(new Tooltip(nome(carteira)));
        escolher.setMaxWidth(Double.MAX_VALUE);
        escolher.setOnAction(e -> selecionar(carteira, false));
        HBox.setHgrow(escolher, Priority.ALWAYS);
        Label tipoCarteira = Indicadores.criar(carteira.getTipo());
        Button opcoes = Icone.OPCOES.botao("Gerenciar " + nome(carteira));
        opcoes.getStyleClass().add("carteira-opcoes");
        opcoes.setOnAction(e -> abrirCarteira(carteira));
        Label codigo = codigo(carteira);
        HBox.setHgrow(codigo, Priority.ALWAYS);
        codigo.setMaxWidth(Double.MAX_VALUE);
        VBox cartao = new VBox(6, linha(escolher, tipoCarteira, opcoes),
                linha(codigo, botaoCopiar(carteira)));
        cartao.setUserData(carteira.getId());
        cartao.getStyleClass().add("carteira-item");
        cartao.setOnMouseClicked(evento -> {
            if (!evento.isStillSincePress() || evento.getButton() != MouseButton.PRIMARY) return;
            Node alvo = evento.getPickResult().getIntersectedNode();
            while (alvo != null && alvo != cartao) {
                if (alvo instanceof ButtonBase) return;
                alvo = alvo.getParent();
            }
            selecionar(carteira, false);
        });
        return cartao;
    }

    private void selecionar(Carteira carteira, boolean recarregarHistorico) {
        boolean mudou = !Objects.equals(selecionada, carteira);
        selecionada = carteira;
        Long id = carteira == null ? null : carteira.getId();
        for (Node cartao : lista.getChildren()) {
            cartao.pseudoClassStateChanged(SELECIONADA, Objects.equals(cartao.getUserData(), id));
        }
        mostrar(detalhes, carteira != null);
        if (mudou) snapshots.getChildren().clear();
        if (carteira == null) {
            versaoHistorico++;
            return;
        }
        apelido.setText(nome(carteira));
        apelido.setTooltip(new Tooltip(nome(carteira)));
        endereco.setText(abreviar(carteira.getEndereco()));
        endereco.setTooltip(new Tooltip(carteira.getEndereco()));
        Indicadores.configurar(tipo, carteira.getTipo());
        mostrarConsulta();
        if (mudou || recarregarHistorico) carregarHistorico(carteira);
    }

    private void abrirCarteira(Carteira carteira) {
        if (!telaAtual() || carregando || salvando) return;
        boolean nova = carteira == null;
        Button excluir = nova ? null : botao("Excluir carteira", "btn-danger");
        if (excluir != null) excluir.setOnAction(e -> confirmarExclusao(carteira, excluir.getScene().getWindow()));
        CarteiraDialog formulario = new CarteiraDialog(perfil, carteira, nova ? null : botaoCopiar(carteira));
        Modal.formulario(janela(), nova ? "Nova carteira" : "Editar carteira",
                nova ? "Adicionar carteira" : "Gerenciar carteira", formulario,
                nova ? "Salvar carteira" : "Salvar apelido", false, excluir, resposta -> {
                    try {
                        salvar(carteira, formulario.dados(), resultado -> {
                            resposta.concluir();
                            notificar(nova ? (resultado.getTipo() == TipoCarteira.CRIADA
                                    ? "Carteira criada" : "Carteira importada") : "Apelido atualizado", "");
                        }, erro -> resposta.falhar(Dialogos.mensagemDeErro(erro)));
                    } catch (IllegalArgumentException erro) {
                        resposta.falhar(erro.getMessage());
                    }
                });
    }

    void salvar(Carteira existente, CarteiraDialog.Dados dados,
                Consumer<Carteira> aoConcluir, Consumer<Throwable> aoFalhar) {
        if (!telaAtual() || salvando || carregando) return;
        salvando = true;
        var servico = contexto.getCarteiraService();
        executar("salvar", () -> {
            if (existente != null) return servico.alterar(existente.getId(), dados.apelido());
            if (dados.tipo() == TipoCarteira.CRIADA) {
                return servico.criarCarteiraAnvil(perfil.getId(), dados.apelido());
            }
            return servico.importarCarteira(perfil.getId(), dados.endereco(), dados.apelido());
        }, resultado -> {
            salvando = false;
            int indice = carteiras.indexOf(resultado);
            if (indice < 0) carteiras.add(resultado);
            else carteiras.set(indice, resultado);
            Long selecao = existente == null || selecionada == null ? resultado.getId() : selecionada.getId();
            atualizarLista(selecao, false);
            if (existente == null) rolagemCarteiras.setVvalue(1);
            aoConcluir.accept(resultado);
        }, erro -> {
            salvando = false;
            aoFalhar.accept(erro);
        });
    }

    private void confirmarExclusao(Carteira carteira, Window gerenciamento) {
        VBox conteudo = new VBox(10, Modal.rotulo(nome(carteira), "secao-titulo"),
                Modal.rotulo(carteira.getEndereco(), "monoespacado"));
        Label vinculos = Modal.rotulo("Consultando vínculos no PostgreSQL…", "modal-mensagem");
        conteudo.getChildren().add(vinculos);
        final boolean[] carregados = {false};
        executar("vinculos",
                () -> contexto.getCarteiraService().vinculos(carteira.getId()), resultado -> {
                    carregados[0] = true;
                    vinculos.setText("A exclusão remove " + resultado.snapshots() + " snapshot(s) e "
                            + resultado.transacoes() + " transação(ões) cujo envio partiu desta carteira. "
                            + "A conta e o saldo no Anvil permanecem disponíveis na rede.");
                }, erro -> vinculos.setText(Dialogos.mensagemDeErro(erro)));
        Modal.formulario(gerenciamento, "Excluir carteira", null, conteudo, "Excluir carteira",
                true, null, resposta -> {
                    if (!carregados[0]) {
                        resposta.falhar("A exclusão exige uma consulta de vínculos bem-sucedida.");
                        return;
                    }
                    executar("excluir", () -> {
                        contexto.getCarteiraService().remover(carteira.getId());
                        return carteira.getId();
                    }, id -> {
                        carteiras.remove(carteira);
                        consultas.remove(id);
                        atualizarLista(selecionada == null ? null : selecionada.getId(), false);
                        resposta.concluir();
                        gerenciamento.hide();
                        notificar("Carteira excluída", "");
                    }, erro -> resposta.falhar(Dialogos.mensagemDeErro(erro)));
                });
    }

    @FXML
    private void consultar() {
        Carteira carteira = selecionada;
        if (carteira == null || !telaAtual() || consultar.isDisabled()) return;
        Long id = carteira.getId();
        Consulta anterior = consultas.get(id);
        BigDecimal ultimoValor = anterior == null ? null : anterior.valor();
        LocalDateTime ultimoHorario = anterior == null ? null : anterior.horario();
        consultas.put(id, new Consulta(ultimoValor, ultimoHorario, true, null));
        mostrarConsulta();
        executar("saldo", () -> contexto.getSaldoService().consultarSaldoOnChain(id), valor -> {
            atualizarConsulta(carteira, new Consulta(valor, LocalDateTime.now(), false, null));
        }, erro -> {
            String mensagem = erro instanceof AnvilIndisponivelException
                    ? "Anvil indisponível. Verifique se o nó está em execução e tente novamente."
                    : "Falha ao consultar o saldo. " + Dialogos.mensagemDeErro(erro);
            atualizarConsulta(carteira, new Consulta(ultimoValor, ultimoHorario, false, mensagem));
        });
    }

    private void atualizarConsulta(Carteira carteira, Consulta resultado) {
        if (!carteiras.contains(carteira)) return;
        consultas.put(carteira.getId(), resultado);
        if (carteira.equals(selecionada)) mostrarConsulta();
    }

    private void mostrarConsulta() {
        Consulta consulta = consultas.get(selecionada.getId());
        consultar.setDisable(consulta != null && consulta.carregando());
        valorOnChain.setText(consulta == null || consulta.valor() == null
                ? "— ETH" : formatarOnChain(consulta.valor()) + " ETH");
        valorOnChain.setTooltip(consulta == null || consulta.valor() == null ? null
                : new Tooltip(consulta.valor().stripTrailingZeros().toPlainString() + " ETH"));
        String legenda = consulta == null ? "Saldo ainda não consultado."
                : consulta.carregando() ? "Consultando a rede…"
                : consulta.erro() == null ? "" : consulta.erro();
        if (consulta != null && consulta.horario() != null) {
            legenda = (legenda.isBlank() ? "" : legenda + "\n")
                    + "Última consulta bem-sucedida em " + DATA.format(consulta.horario()) + ".";
        }
        estado(detalheOnChain, legenda, consulta != null && consulta.erro() != null);
    }

    private void carregarHistorico(Carteira carteira) {
        long versao = ++versaoHistorico;
        estado(estadoHistorico, "Carregando snapshots…", false);
        executar("historico", () -> contexto.getSaldoService().listar(carteira.getId(), null, null, null), saldos -> {
            if (versao != versaoHistorico) return;
            List<Saldo> recentes = new ArrayList<>(saldos);
            Collections.reverse(recentes);
            snapshots.getChildren().setAll(recentes.stream().map(this::linhaSnapshot).toList());
            estado(estadoHistorico, recentes.isEmpty() ? "Nenhum snapshot registrado." : "", false);
        }, erro -> {
            if (versao == versaoHistorico) estado(estadoHistorico, Dialogos.mensagemDeErro(erro), true);
        });
    }

    private HBox linhaSnapshot(Saldo saldo) {
        Label valor = Modal.rotulo(saldo.getValorEth().stripTrailingZeros().toPlainString()
                .replace('.', ',') + " " + saldo.getAtivo(), "campo-rotulo");
        Label data = Modal.rotulo(data(saldo), "texto-mudo");
        VBox informacoes = new VBox(4, valor, data);
        HBox.setHgrow(informacoes, Priority.ALWAYS);
        Button editar = botao("Editar", "btn-ghost");
        editar.setOnAction(e -> editarSnapshot(saldo));
        Button remover = botao("Remover", "btn-ghost");
        remover.getStyleClass().add("snapshot-remover");
        remover.setOnAction(e -> removerSnapshot(saldo));
        HBox linha = linha(informacoes, editar, remover);
        linha.getStyleClass().add("snapshot-item");
        return linha;
    }

    @FXML
    private void registrarSnapshot() {
        Carteira carteira = selecionada;
        if (carteira == null || !telaAtual()) return;
        VBox conteudo = new VBox(8, Modal.rotulo(nome(carteira), "secao-titulo"), codigo(carteira),
                Modal.rotulo("O saldo atual será lido no Anvil e gravado como um novo snapshot no PostgreSQL.",
                        "modal-mensagem"));
        Modal.formulario(janela(), "Registrar snapshot", "Histórico de snapshots", conteudo,
                "Registrar snapshot", false, null, resposta -> alterarHistorico(carteira,
                        () -> contexto.getSaldoService().registrarSnapshot(carteira.getId()),
                        "Snapshot registrado", resposta));
    }

    private void editarSnapshot(Saldo saldo) {
        Carteira carteira = selecionada;
        TextField entrada = new TextField(saldo.getValorEth().toPlainString());
        entrada.setId("valor-snapshot");
        VBox conteudo = new VBox(10, Modal.rotulo(nome(carteira) + " · " + data(saldo), "texto-mudo"),
                CarteiraDialog.campo("Valor em ETH", entrada));
        Modal.formulario(janela(), "Editar snapshot", "Histórico de snapshots", conteudo,
                "Salvar valor", false, null, resposta -> {
                    BigDecimal valor;
                    try {
                        valor = new BigDecimal(entrada.getText().trim().replace(',', '.'));
                    } catch (NumberFormatException erro) {
                        resposta.falhar("Informe um valor em ETH com ponto ou vírgula decimal.");
                        return;
                    }
                    alterarHistorico(carteira, () -> contexto.getSaldoService().alterar(saldo.getId(), valor),
                            "Snapshot atualizado", resposta);
                });
    }

    private void removerSnapshot(Saldo saldo) {
        Carteira carteira = selecionada;
        Label aviso = Modal.rotulo("Remover do PostgreSQL o snapshot de " + data(saldo)
                + " da carteira " + nome(carteira) + "?", "modal-mensagem");
        Modal.formulario(janela(), "Remover snapshot", "Histórico de snapshots", aviso,
                "Remover snapshot", true, null, resposta -> alterarHistorico(carteira, () -> {
                    contexto.getSaldoService().remover(saldo.getId());
                    return null;
                }, "Snapshot removido", resposta));
    }

    private void alterarHistorico(Carteira carteira, Callable<?> operacao, String mensagem, Modal.Resposta resposta) {
        executar("snapshot", operacao, resultado -> {
            if (carteira.equals(selecionada)) carregarHistorico(carteira);
            resposta.concluir();
            notificar(mensagem, "Histórico local no PostgreSQL.");
        }, erro -> resposta.falhar(Dialogos.mensagemDeErro(erro)));
    }

    private <T> void executar(String nome, Callable<T> operacao, Consumer<T> sucesso, Consumer<Throwable> falha) {
        Task<T> tarefa = new Task<>() {
            @Override protected T call() throws Exception { return operacao.call(); }
        };
        tarefa.setOnSucceeded(e -> {
            if (telaAtual()) sucesso.accept(tarefa.getValue());
        });
        tarefa.setOnFailed(e -> {
            if (telaAtual()) falha.accept(tarefa.getException());
        });
        Thread thread = new Thread(tarefa, "carteiras-" + nome);
        thread.setDaemon(true);
        thread.start();
    }

    private boolean telaAtual() {
        return perfil != null && !telaRemovida && aplicacao.getContexto() == contexto
                && contexto.getUsuarioAtivo() == perfil;
    }

    private Button botaoCopiar(Carteira carteira) {
        Button copiar = botao("Copiar", "btn-ghost");
        copiar.setTooltip(new Tooltip("Copiar endereço completo"));
        copiar.setOnAction(e -> copiar(carteira.getEndereco()));
        return copiar;
    }

    private void copiar(String codigo) {
        ClipboardContent conteudo = new ClipboardContent();
        conteudo.putString(codigo);
        if (Clipboard.getSystemClipboard().setContent(conteudo)) {
            notificar("Endereço copiado", "O endereço completo está na área de transferência.");
        } else {
            aplicacao.notificacoes().mostrar(Notificacoes.Tipo.ERRO, "Falha ao copiar", "Tente novamente.");
        }
    }

    private void notificar(String titulo, String mensagem) {
        aplicacao.notificacoes().mostrar(Notificacoes.Tipo.SUCESSO, titulo, mensagem);
    }

    private Window janela() {
        return pagina.getScene().getWindow();
    }

    private static Label codigo(Carteira carteira) {
        Label codigo = Modal.rotulo(abreviar(carteira.getEndereco()), "monoespacado");
        codigo.setTooltip(new Tooltip(carteira.getEndereco()));
        return codigo;
    }

    private static String abreviar(String valor) {
        return valor.length() <= 18 ? valor : valor.substring(0, 9) + "…" + valor.substring(valor.length() - 7);
    }

    private static String nome(Carteira carteira) {
        return carteira.getApelido() == null || carteira.getApelido().isBlank() ? "Carteira" : carteira.getApelido();
    }

    private static String data(Saldo saldo) {
        return saldo.getDataHora() == null ? "Data indisponível" : DATA.format(saldo.getDataHora());
    }

    private static String formatarOnChain(BigDecimal valor) {
        BigDecimal arredondado = valor.setScale(4, RoundingMode.HALF_UP);
        if (valor.signum() > 0 && arredondado.signum() == 0) return "< 0,0001";
        return String.format(Locale.forLanguageTag("pt-BR"), "%,.4f", arredondado);
    }

    private static Button botao(String texto, String classe) {
        Button botao = new Button(texto);
        botao.getStyleClass().add(classe);
        return botao;
    }

    private static HBox linha(Node... nos) {
        HBox caixa = new HBox(8, nos);
        caixa.setAlignment(Pos.CENTER_LEFT);
        return caixa;
    }

    private static void estado(Label rotulo, String texto, boolean erro) {
        rotulo.getStyleClass().removeAll("texto-mudo", "texto-erro");
        rotulo.getStyleClass().add(erro ? "texto-erro" : "texto-mudo");
        rotulo.setText(texto);
        mostrar(rotulo, !texto.isEmpty());
    }

    private static void mostrar(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);
    }

    boolean isSalvando() {
        return salvando;
    }
}
