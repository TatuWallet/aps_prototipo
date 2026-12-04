package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.ui.MoedasUi.Moeda;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

public class CotacoesController implements TelaController {
    private enum Modo { CATALOGO, DETALHES, HISTORICO }

    @FXML private ScrollPane rolagem;
    @FXML private StackPane margens;
    @FXML private VBox conteudo;

    private final TextField busca = new TextField();
    private final ToggleButton todas = new ToggleButton("Todas");
    private final ToggleButton favoritas = new ToggleButton("Favoritas");
    private final Button nova = botao("Nova criptomoeda", "btn-primary", Icone.ADICIONAR);
    private final Label quantidade = Modal.rotulo("", "texto-mudo");
    private final FlowPane grade = new FlowPane(14, 14);
    private final VBox catalogo = new VBox(16);
    private final Set<Long> favoritosPendentes = new HashSet<>();
    private AplicacaoController aplicacao;
    private ContextoAplicacao contexto;
    private Usuario perfil;
    private Modo modo = Modo.CATALOGO;
    private Long moedaId;
    private List<Moeda> moedas = List.of();
    private Task<?> leitura;
    private boolean catalogoCarregado;
    private FiltroHistorico filtroHistorico = FiltroHistorico.VAZIO;

    @FXML
    private void initialize() {
        busca.setId("busca-criptomoedas");
        busca.setPromptText("Buscar por nome ou símbolo");
        busca.setAccessibleText("Buscar por nome ou símbolo");
        busca.setPrefWidth(310);
        busca.textProperty().addListener((prop, antes, depois) -> renderizarGrade());

        ToggleGroup filtros = new ToggleGroup();
        favoritas.setId("filtro-favoritas");
        todas.setId("filtro-todas");
        for (ToggleButton filtro : List.of(todas, favoritas)) {
            filtro.getStyleClass().addAll("btn-secondary", "cripto-filtro");
            filtro.setToggleGroup(filtros);
            filtro.setOnAction(evento -> {
                filtro.setSelected(true);
                renderizarGrade();
            });
        }
        todas.setSelected(true);
        Button historico = botao("Histórico de cotações", "btn-ghost", null);
        historico.setOnAction(evento -> {
            modo = Modo.HISTORICO;
            moedaId = null;
            filtroHistorico = FiltroHistorico.VAZIO;
            carregar();
        });
        nova.setOnAction(evento -> formularioMoeda(null));
        nova.setMinWidth(Region.USE_PREF_SIZE);
        HBox seletor = new HBox(6, todas, favoritas);
        FlowPane controles = new FlowPane(12, 10, busca, seletor, historico);
        controles.setAlignment(Pos.CENTER_LEFT);
        controles.getStyleClass().add("card");
        grade.setId("grade-criptomoedas");
        quantidade.setId("quantidade-criptomoedas");
        grade.widthProperty().addListener((prop, antes, depois) -> ajustarGrade());
        catalogo.getChildren().addAll(controles, quantidade, grade);
        rolagem.sceneProperty().addListener((prop, antes, depois) -> {
            if (depois == null && leitura != null) leitura.cancel();
        });
    }

    void prepararMoeda(Long id) {
        moedaId = id;
        modo = Modo.DETALHES;
        filtroHistorico = FiltroHistorico.VAZIO;
    }

    void mostrarFavoritas() {
        favoritas.setSelected(true);
        if (contexto != null) voltar();
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }

    @Override
    public void aoAbrir() {
        contexto = aplicacao.getContexto();
        perfil = contexto.getUsuarioAtivo();
        carregar();
    }

    void voltar() {
        if (modo == Modo.CATALOGO) {
            if (catalogoCarregado) renderizarGrade();
            return;
        }
        modo = Modo.CATALOGO;
        moedaId = null;
        carregar();
    }

    private void iniciarVista() {
        if (leitura != null) leitura.cancel();
        if (modo == Modo.CATALOGO) aplicacao.definirAcoesCabecalho(nova);
        else aplicacao.definirAcoesCabecalho();
    }

    private void carregar() {
        iniciarVista();
        rolagem.setVvalue(0);
        if (modo == Modo.CATALOGO) nova.setDisable(true);
        estado("Carregando " + (modo == Modo.CATALOGO ? "criptomoedas…" : "cotações…"), true);
        Long usuario = perfil.getId();
        Long id = moedaId;
        Modo destino = modo;
        leitura = MoedasUi.executar(() -> {
            List<Moeda> ativos = MoedasUi.consultar(contexto, usuario);
            List<PrecoHistorico> cotacoes = destino == Modo.CATALOGO ? List.of()
                    : contexto.getCotacaoService().listarHistorico(id, null, null);
            return new Dados(ativos, cotacoes);
        }, dados -> {
            if (!ativo() || modo != destino || !Objects.equals(moedaId, id)) return;
            leitura = null;
            moedas = dados.moedas();
            catalogoCarregado = true;
            if (modo == Modo.CATALOGO) exibirCatalogo();
            else if (modo == Modo.HISTORICO) conteudo.getChildren().setAll(botaoVoltar(), historico(dados.cotacoes(), true));
            else {
                Moeda moeda = moedas.stream().filter(item -> item.cripto().getId().equals(id)).findFirst().orElse(null);
                if (moeda == null) estado("Esta criptomoeda não está mais disponível.", false);
                else exibirDetalhes(moeda, dados.cotacoes());
            }
        }, erro -> {
            if (!ativo() || modo != destino || !Objects.equals(moedaId, id)) return;
            leitura = null;
            catalogoCarregado = false;
            nova.setDisable(false);
            estado("Não foi possível carregar os dados do PostgreSQL.", false);
        });
    }

    private void estado(String mensagem, boolean carregando) {
        HBox estado = new HBox(12);
        estado.setAlignment(Pos.CENTER_LEFT);
        estado.getStyleClass().add("card");
        Label rotulo = Modal.rotulo(mensagem, carregando ? "texto-mudo" : "texto-erro");
        rotulo.setId("estado-criptomoedas");
        if (carregando) {
            ProgressIndicator progresso = new ProgressIndicator();
            progresso.setPrefSize(24, 24);
            estado.getChildren().add(progresso);
        }
        estado.getChildren().add(rotulo);
        if (!carregando) {
            Button tentar = botao("Tentar novamente", "btn-secondary", Icone.ATUALIZAR);
            tentar.setOnAction(e -> carregar());
            estado.getChildren().add(tentar);
        }
        if (modo == Modo.CATALOGO) conteudo.getChildren().setAll(estado);
        else conteudo.getChildren().setAll(botaoVoltar(), estado);
    }

    private void exibirCatalogo() {
        nova.setDisable(false);
        conteudo.getChildren().setAll(catalogo);
        renderizarGrade();
    }

    private void renderizarGrade() {
        List<Moeda> exibidas = moedas.stream()
                .filter(moeda -> corresponde(moeda, busca.getText(), favoritas.isSelected())).toList();
        int total = exibidas.size();
        quantidade.setText(total + (total == 1 ? " ativo exibido" : " ativos exibidos"));
        grade.getChildren().setAll(exibidas.stream().map(this::card).toList());
        if (total == 0) {
            String vazio;
            if (moedas.isEmpty()) vazio = "Nenhuma criptomoeda cadastrada.";
            else if (favoritas.isSelected() && moedas.stream().noneMatch(moeda -> moeda.favoritoId() != null)) {
                vazio = "Você ainda não tem criptomoedas favoritas.";
            } else vazio = "Nenhuma criptomoeda corresponde à busca.";
            Label aviso = Modal.rotulo(vazio, "texto-mudo");
            aviso.getStyleClass().add("card");
            grade.getChildren().add(aviso);
        }
        ajustarGrade();
    }

    static boolean corresponde(Moeda moeda, String texto, boolean soFavoritas) {
        String termo = texto.strip().toLowerCase(Locale.ROOT);
        return (!soFavoritas || moeda.favoritoId() != null)
                && (moeda.cripto().getNome().toLowerCase(Locale.ROOT).contains(termo)
                || moeda.cripto().getSimbolo().toLowerCase(Locale.ROOT).contains(termo));
    }

    private void ajustarGrade() {
        double largura = grade.getWidth();
        if (largura <= 0) return;
        int colunas = Math.max(1, Math.min(4, (int) ((largura + grade.getHgap()) / (225 + grade.getHgap()))));
        double card = Math.floor((largura - (colunas - 1) * grade.getHgap()) / colunas);
        grade.getChildren().stream().filter(StackPane.class::isInstance).map(StackPane.class::cast)
                .forEach(no -> no.setPrefWidth(card));
    }

    private StackPane card(Moeda moeda) {
        Criptomoeda cripto = moeda.cripto();
        String preco = moeda.cotacao() == null ? "Sem cotação registrada" : MoedasUi.reais(moeda.cotacao().getPreco());
        VBox info = new VBox(8, MoedasUi.avatar(cripto.getSimbolo()),
                Modal.rotulo(cripto.getSimbolo(), "card-titulo"), Modal.rotulo(cripto.getNome(), "cripto-card-nome"),
                Modal.rotulo(preco, moeda.cotacao() == null ? "texto-mudo" : "dashboard-cotacao"));
        Button detalhes = new Button();
        detalhes.getStyleClass().add("dashboard-detalhes-moeda");
        detalhes.setGraphic(info);
        detalhes.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        detalhes.setAccessibleText("Abrir " + cripto.getSimbolo() + ", " + cripto.getNome() + ". " + preco);
        detalhes.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        detalhes.setOnAction(evento -> {
            prepararMoeda(cripto.getId());
            carregar();
        });
        Button estrela = estrela(moeda);
        StackPane.setAlignment(estrela, Pos.TOP_RIGHT);
        StackPane.setMargin(estrela, new Insets(12, 12, 0, 0));
        StackPane card = new StackPane(detalhes, estrela);
        card.setMinWidth(0);
        card.setPrefHeight(162);
        card.getStyleClass().add("dashboard-moeda");
        return card;
    }

    private void exibirDetalhes(Moeda moeda, List<PrecoHistorico> cotacoes) {
        Criptomoeda cripto = moeda.cripto();
        Button estrela = estrela(moeda);
        MenuButton opcoes = new MenuButton("Opções", Icone.OPCOES.criar());
        opcoes.getStyleClass().add("btn-secondary");
        opcoes.getItems().add(item("Editar criptomoeda", Icone.EDITAR, () -> formularioMoeda(cripto)));
        if (moeda.favoritoId() != null) {
            opcoes.getItems().add(item("Trocar moeda favorita", Icone.FAVORITAR, () -> trocarFavorito(moeda)));
        }
        opcoes.getItems().add(item("Excluir criptomoeda", Icone.EXCLUIR, () -> excluirMoeda(cripto)));
        Label nome = Modal.rotulo(cripto.getNome(), "cripto-identidade");
        VBox nomes = new VBox(3, nome, Modal.rotulo(cripto.getSimbolo(), "texto-mudo"));
        nomes.setMinWidth(0);
        HBox.setHgrow(nomes, Priority.ALWAYS);
        HBox identidade = new HBox(12, MoedasUi.avatar(cripto.getSimbolo()), nomes, estrela, opcoes);
        identidade.setAlignment(Pos.CENTER_LEFT);

        PrecoHistorico maisRecente = cotacoes.isEmpty() ? null : cotacoes.get(cotacoes.size() - 1);
        Label valor = Modal.rotulo(maisRecente == null ? "Sem cotação registrada"
                : MoedasUi.reais(maisRecente.getPreco()), "cripto-preco");
        valor.setId("ultima-cotacao");
        Label data = Modal.rotulo(maisRecente == null ? "Registre a primeira cotação manual."
                : "Registro manual · " + GraficoCotacoes.dataHora(maisRecente.getDataHora()), "texto-mudo");
        Button registrar = botao("Registrar cotação", "btn-primary", Icone.ADICIONAR);
        registrar.setOnAction(e -> formularioCotacao(cripto, null));
        VBox ultima = new VBox(9, Modal.rotulo("ÚLTIMA COTAÇÃO REGISTRADA", "dashboard-identificador"),
                valor, data, registrar);
        ultima.getStyleClass().addAll("card", "cripto-ultima");

        VBox grafico = new VBox(10, Modal.rotulo("Evolução das cotações", "card-titulo"),
                cotacoes.isEmpty() ? Modal.rotulo("O gráfico será exibido após o primeiro registro.", "texto-mudo")
                        : GraficoCotacoes.criar(cotacoes));
        grafico.getStyleClass().add("card");
        conteudo.getChildren().setAll(botaoVoltar(), identidade, ultima, grafico, historico(cotacoes, false));
    }

    private VBox historico(List<PrecoHistorico> cotacoes, boolean geral) {
        var tabela = new TableView<PrecoHistorico>();
        tabela.setId("historico-cotacoes");
        tabela.getStyleClass().add("tabela");
        tabela.setPlaceholder(Modal.rotulo("Nenhuma cotação para os filtros selecionados.", "texto-mudo"));
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabela.setFixedCellSize(48);
        if (geral) tabela.getColumns().add(coluna("Moeda", 86, c -> c.getCriptomoeda().getSimbolo(), Function.identity()));
        tabela.getColumns().add(coluna("Data e hora", 174, PrecoHistorico::getDataHora, GraficoCotacoes::dataHora));
        tabela.getColumns().add(coluna("Valor em BRL", 163, PrecoHistorico::getPreco, MoedasUi::reais));
        TableColumn<PrecoHistorico, Void> acoes = new TableColumn<>("Ações");
        acoes.setMinWidth(175);
        acoes.setSortable(false);
        acoes.setCellFactory(coluna -> new TableCell<>() {
            private final Button editar = botao("Editar", "btn-secondary", null);
            private final Button remover = botao("Remover", "btn-danger", null);
            private final HBox botoes = new HBox(6, editar, remover);
            {
                botoes.setAlignment(Pos.CENTER_LEFT);
                editar.setOnAction(e -> {
                    PrecoHistorico registro = getTableRow().getItem();
                    formularioCotacao(registro.getCriptomoeda(), registro);
                });
                remover.setOnAction(e -> excluirCotacao(getTableRow().getItem()));
            }
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                setGraphic(vazio ? null : botoes);
            }
        });
        tabela.getColumns().add(acoes);

        ComboBox<Criptomoeda> filtroMoeda = seletorMoedas(moedas.stream().map(Moeda::cripto).toList());
        filtroMoeda.setPromptText("Todas as moedas");
        filtroMoeda.setAccessibleText("Filtrar histórico por moeda");
        filtroMoeda.getItems().stream().filter(moeda -> moeda.getId().equals(filtroHistorico.moedaId()))
                .findFirst().ifPresent(filtroMoeda::setValue);
        DatePicker de = filtroData("Data inicial");
        DatePicker ate = filtroData("Data final");
        de.setValue(filtroHistorico.inicio());
        ate.setValue(filtroHistorico.fim());
        Label erro = Modal.rotulo("", "texto-erro");
        erro.managedProperty().bind(erro.textProperty().isNotEmpty());
        erro.visibleProperty().bind(erro.managedProperty());
        List<PrecoHistorico> recentes = new ArrayList<>(cotacoes);
        Collections.reverse(recentes);
        Runnable aplicar = () -> {
            LocalDate inicio;
            LocalDate fim;
            try {
                inicio = de.getConverter().fromString(de.getEditor().getText());
                fim = ate.getConverter().fromString(ate.getEditor().getText());
            } catch (DateTimeParseException invalida) {
                erro.setText("Informe datas válidas.");
                return;
            }
            if (inicio != null && fim != null && inicio.isAfter(fim)) {
                erro.setText("A data inicial deve ser anterior ou igual à data final.");
                return;
            }
            erro.setText("");
            Criptomoeda selecionada = filtroMoeda.getValue();
            filtroHistorico = new FiltroHistorico(selecionada == null ? null : selecionada.getId(), inicio, fim);
            tabela.getItems().setAll(recentes.stream().filter(registro -> {
                LocalDate dia = registro.getDataHora().toLocalDate();
                return (selecionada == null || selecionada.getId().equals(registro.getCriptomoeda().getId()))
                        && (inicio == null || !dia.isBefore(inicio)) && (fim == null || !dia.isAfter(fim));
            }).toList());
            tabela.sort();
            tabela.setPrefHeight(34 + 48 * Math.max(2, Math.min(7, tabela.getItems().size())));
        };
        Button filtrar = botao("Filtrar", "btn-secondary", null);
        filtrar.setOnAction(e -> aplicar.run());
        Button limpar = botao("Limpar", "btn-ghost", null);
        limpar.setOnAction(e -> {
            filtroMoeda.setValue(null);
            de.setValue(null);
            de.getEditor().clear();
            ate.setValue(null);
            ate.getEditor().clear();
            aplicar.run();
        });
        FlowPane filtros = new FlowPane(8, 8);
        if (geral) filtros.getChildren().add(MoedasUi.campo("Criptomoeda", filtroMoeda));
        filtros.setAlignment(Pos.BOTTOM_LEFT);
        filtros.getChildren().addAll(MoedasUi.campo("Data inicial", de), MoedasUi.campo("Data final", ate), filtrar, limpar);
        aplicar.run();
        VBox painel = new VBox(12, Modal.rotulo("Histórico de cotações", "card-titulo"), filtros, erro, tabela);
        painel.getStyleClass().add("card");
        return painel;
    }

    private void formularioMoeda(Criptomoeda moeda) {
        MoedasUi.formulario(janela(), contexto, moeda, this::ativo, alterada ->
                atualizar(moeda == null ? "Criptomoeda cadastrada" : "Criptomoeda atualizada", alterada.getSimbolo()));
    }

    private void formularioCotacao(Criptomoeda moeda, PrecoHistorico existente) {
        CotacaoDialog.abrir(janela(), contexto, moeda, existente, salva -> {
            if (ativo()) atualizar(existente == null ? "Cotação registrada" : "Cotação atualizada", moeda.getSimbolo());
        });
    }

    private void excluirMoeda(Criptomoeda moeda) {
        String aviso = "Excluir " + moeda.getNome() + " (" + moeda.getSimbolo() + ") do catálogo de todos os perfis?"
                + "\n\nO PostgreSQL impede a exclusão enquanto houver cotações ou favoritos vinculados em qualquer perfil.";
        Modal.formulario(janela(), "Excluir criptomoeda", null, Modal.rotulo(aviso, "card-descricao"),
                "Excluir criptomoeda", true, null, resposta -> MoedasUi.executar(() -> {
                    contexto.getCriptomoedaService().remover(moeda.getId());
                    return moeda.getSimbolo();
                }, simbolo -> {
                    resposta.concluir();
                    if (!ativo()) return;
                    modo = Modo.CATALOGO;
                    moedaId = null;
                    atualizar("Criptomoeda excluída", simbolo);
                }, erro -> resposta.falhar(MoedasUi.mensagem(erro, "Não foi possível excluir a criptomoeda."))));
    }

    private void excluirCotacao(PrecoHistorico cotacao) {
        String simbolo = cotacao.getCriptomoeda().getSimbolo();
        String aviso = "Remover a cotação de " + simbolo + " de " + GraficoCotacoes.dataHora(cotacao.getDataHora())
                + " no valor de " + MoedasUi.reais(cotacao.getPreco()) + " do histórico compartilhado entre os perfis?";
        Modal.formulario(janela(), "Remover cotação", null, Modal.rotulo(aviso, "card-descricao"), "Remover cotação",
                true, null, resposta -> MoedasUi.executar(() -> {
                    contexto.getCotacaoService().remover(cotacao.getId());
                    return simbolo;
                }, removida -> {
                    resposta.concluir();
                    if (ativo()) atualizar("Cotação removida", removida);
                }, erro -> resposta.falhar(MoedasUi.mensagem(erro, "Não foi possível remover a cotação."))));
    }

    private Button estrela(Moeda moeda) {
        Button estrela = Icone.FAVORITAR.botao("Favorito");
        estrela.getStyleClass().add("dashboard-favorito");
        Long id = moeda.cripto().getId();
        estrela.setDisable(favoritosPendentes.contains(id));
        MoedasUi.configurarEstrela(estrela, moeda.cripto(), moeda.favoritoId(), () -> {
            if (!favoritosPendentes.add(id)) return;
            estrela.setDisable(true);
            Long usuario = perfil.getId();
            MoedasUi.executar(() -> MoedasUi.alternarFavorito(contexto, usuario, moeda), favorito -> {
                favoritosPendentes.remove(id);
                if (ativo()) atualizar(favorito == null ? "Favorito removido" : "Favorito adicionado",
                        moeda.cripto().getSimbolo());
            }, erro -> {
                favoritosPendentes.remove(id);
                if (!ativo()) return;
                aplicacao.notificacoes().mostrar(Notificacoes.Tipo.ERRO, "Favorito não atualizado",
                        MoedasUi.mensagem(erro, "Não foi possível atualizar o favorito no PostgreSQL."));
                carregar();
            });
        });
        return estrela;
    }

    private void trocarFavorito(Moeda moeda) {
        ComboBox<Criptomoeda> seletor = seletorMoedas(moedas.stream().map(Moeda::cripto).toList());
        seletor.setValue(moeda.cripto());
        seletor.setMaxWidth(Double.MAX_VALUE);
        Modal.formulario(janela(), "Trocar moeda favorita", moeda.cripto().getSimbolo(),
                MoedasUi.campo("Criptomoeda", seletor), "Salvar alterações", false, null, resposta -> {
                    Criptomoeda destino = seletor.getValue();
                    if (destino == null) {
                        resposta.falhar("Selecione uma criptomoeda.");
                        return;
                    }
                    MoedasUi.executar(() -> contexto.getFavoritoService().alterar(moeda.favoritoId(), destino.getId()),
                            favorito -> {
                                resposta.concluir();
                                if (ativo()) atualizar("Favorito atualizado", destino.getSimbolo());
                            }, erro -> resposta.falhar(MoedasUi.mensagem(erro, "Não foi possível atualizar o favorito.")));
                });
    }

    private void atualizar(String titulo, String simbolo) {
        aplicacao.notificacoes().mostrar(Notificacoes.Tipo.SUCESSO, titulo, simbolo);
        carregar();
    }

    private Button botaoVoltar() {
        Button voltar = botao("Voltar para criptomoedas", "btn-ghost", Icone.VOLTAR);
        voltar.setId("voltar-criptomoedas");
        voltar.setOnAction(e -> voltar());
        return voltar;
    }

    private static Button botao(String texto, String estilo, Icone icone) {
        Button botao = new Button(texto);
        botao.getStyleClass().add(estilo);
        if (icone != null) botao.setGraphic(icone.criar());
        return botao;
    }

    private static MenuItem item(String texto, Icone icone, Runnable acao) {
        MenuItem item = new MenuItem(texto, icone.criar());
        item.setOnAction(e -> acao.run());
        return item;
    }

    private static <T> TableColumn<PrecoHistorico, T> coluna(String nome, double largura,
                                                            Function<PrecoHistorico, T> valor, Function<T, String> formatar) {
        TableColumn<PrecoHistorico, T> coluna = new TableColumn<>(nome);
        coluna.setPrefWidth(largura);
        coluna.setCellValueFactory(celula -> new ReadOnlyObjectWrapper<>(valor.apply(celula.getValue())));
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(T item, boolean vazia) {
                super.updateItem(item, vazia);
                setText(vazia || item == null ? null : formatar.apply(item));
            }
        });
        return coluna;
    }

    private static DatePicker filtroData(String nome) {
        DatePicker campo = CotacaoDialog.campoData(nome);
        campo.setPrefWidth(130);
        return campo;
    }

    private static ComboBox<Criptomoeda> seletorMoedas(List<Criptomoeda> moedas) {
        ComboBox<Criptomoeda> seletor = new ComboBox<>();
        seletor.getItems().setAll(moedas);
        seletor.setConverter(new StringConverter<>() {
            @Override public String toString(Criptomoeda moeda) {
                return moeda == null ? "" : moeda.getSimbolo() + " · " + moeda.getNome();
            }
            @Override public Criptomoeda fromString(String texto) { return null; }
        });
        return seletor;
    }

    private boolean ativo() {
        return rolagem.getScene() != null && aplicacao.getContexto() == contexto && contexto.getUsuarioAtivo() == perfil;
    }
    private Window janela() { return rolagem.getScene().getWindow(); }

    private record Dados(List<Moeda> moedas, List<PrecoHistorico> cotacoes) { }

    private record FiltroHistorico(Long moedaId, LocalDate inicio, LocalDate fim) {
        private static final FiltroHistorico VAZIO = new FiltroHistorico(null, null, null);
    }
}
