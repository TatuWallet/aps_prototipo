package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;

public class DashboardController implements TelaController {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final PseudoClass PARCIAL = PseudoClass.getPseudoClass("parcial");
    private static final PseudoClass EMPILHADO = PseudoClass.getPseudoClass("empilhado");

    @FXML private ScrollPane rolagem;
    @FXML private BorderPane painelSaldo;
    @FXML private VBox resumoSaldo;
    @FXML private FlowPane atalhos, grade;
    @FXML private Label valorSaldo, unidadeSaldo, situacaoSaldo, avisoSaldo, avisoMoedas;
    @FXML private Button atualizarSaldo, novaCarteira, enviarEth, movimentacaoFiat, novaMoeda, recarregarMoedas;
    @FXML private ProgressIndicator progressoSaldo, progressoMoedas;
    @FXML private HBox estadoMoedas;

    private AplicacaoController aplicacao;
    private ContextoAplicacao contexto;
    private Usuario perfil;
    private Task<?> consultaSaldo, consultaMoedas;

    @FXML
    public void initialize() {
        atualizarSaldo.getStyleClass().add("btn-icone");
        atualizarSaldo.setGraphic(Icone.ATUALIZAR.criar());
        atualizarSaldo.setAccessibleText("Atualizar saldo");
        atualizarSaldo.setTooltip(new Tooltip("Atualizar saldo"));
        novaCarteira.setGraphic(Icone.ADICIONAR.criar());
        enviarEth.setGraphic(Icone.TRANSACOES.criar());
        movimentacaoFiat.setGraphic(Icone.FIAT.criar());
        novaMoeda.setGraphic(Icone.ADICIONAR.criar());

        painelSaldo.widthProperty().addListener((prop, anterior, largura) -> organizarSaldo(largura.doubleValue()));
        grade.widthProperty().addListener((prop, anterior, largura) -> dimensionarCards());
        rolagem.sceneProperty().addListener((prop, anterior, cena) -> {
            if (cena == null) {
                if (consultaSaldo != null) consultaSaldo.cancel();
                if (consultaMoedas != null) consultaMoedas.cancel();
            }
        });
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
    }

    @Override
    public void aoAbrir() {
        contexto = aplicacao.getContexto();
        perfil = contexto.getUsuarioAtivo();
        carregarSaldo();
        carregarMoedas();
    }

    @FXML
    private void abrirCarteiras() {
        aplicacao.navegar(Pagina.CARTEIRAS, tela -> ((CarteirasController) tela).prepararCadastro());
    }

    @FXML
    private void abrirTransacoes() {
        aplicacao.navegar(Pagina.TRANSACOES);
    }

    @FXML
    private void abrirFiat() {
        aplicacao.navegar(Pagina.MOVIMENTACOES_FIAT);
    }

    @FXML
    private void carregarSaldo() {
        if (consultaSaldo != null) return;
        exibirSaldo(null, null, "Carregando saldos...", false);
        mostrar(progressoSaldo, true);
        mostrar(atualizarSaldo, false);

        Long usuarioId = perfil.getId();
        consultaSaldo = executar(acao -> thread(acao, "dashboard-saldo").start(),
                () -> consolidar(contexto.getCarteiraService().listarPorUsuario(usuarioId),
                        contexto.getAnvilClient()::obterSaldoEth),
                saldo -> {
                    finalizarSaldo();
                    aplicarSaldo(saldo);
                },
                erro -> {
                    finalizarSaldo();
                    exibirSaldo(null, null, erro instanceof PersistenciaException
                            ? "Não foi possível consultar as carteiras no PostgreSQL."
                            : "Não foi possível carregar o saldo do portfólio.", false);
                });
    }

    private void finalizarSaldo() {
        consultaSaldo = null;
        mostrar(progressoSaldo, false);
        mostrar(atualizarSaldo, true);
    }

    private void aplicarSaldo(SaldoPortfolio saldo) {
        if (saldo.carteiras() == 0) {
            exibirSaldo(saldo.total(), null, "Você ainda não possui carteiras cadastradas.", false);
        } else if (saldo.consultadas() == 0) {
            exibirSaldo(null, null, saldo.anvilIndisponivel() ? "Anvil indisponível. Tente atualizar o saldo."
                    : "Nenhuma carteira pôde ser consultada. Tente atualizar o saldo.", false);
        } else if (saldo.consultadas() < saldo.carteiras()) {
            exibirSaldo(saldo.total(), "Parcial",
                    "Saldo de %d de %d carteiras. Tente atualizar.".formatted(saldo.consultadas(), saldo.carteiras()), true);
        } else {
            exibirSaldo(saldo.total(), "Consolidado", "Saldo on-chain às " + LocalTime.now().format(HORA) + ".", false);
        }
    }

    private void exibirSaldo(BigDecimal saldo, String situacao, String aviso, boolean parcial) {
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(4);
        formato.setMaximumFractionDigits(4);
        valorSaldo.setText(saldo == null ? "—" : formato.format(saldo));
        mostrar(unidadeSaldo, saldo != null);
        situacaoSaldo.setText(situacao);
        situacaoSaldo.pseudoClassStateChanged(PARCIAL, parcial);
        mostrar(situacaoSaldo, situacao != null);
        avisoSaldo.setText(aviso);
    }

    static SaldoPortfolio consolidar(List<Carteira> carteiras, Function<String, BigDecimal> consultar) {
        BigDecimal total = BigDecimal.ZERO;
        int consultadas = 0;
        boolean anvilIndisponivel = false;
        for (Carteira carteira : carteiras) {
            if (Thread.currentThread().isInterrupted()) break;
            try {
                total = total.add(consultar.apply(carteira.getEndereco()));
                consultadas++;
            } catch (AnvilIndisponivelException erro) {
                anvilIndisponivel = true;
            } catch (RuntimeException erro) {
                // Uma resposta inválida para uma carteira não invalida os demais saldos.
            }
        }
        return new SaldoPortfolio(total, carteiras.size(), consultadas, anvilIndisponivel);
    }

    @FXML
    private void carregarMoedas() {
        if (consultaMoedas != null) return;
        novaMoeda.setDisable(true);
        mostrar(grade, false);
        mostrar(estadoMoedas, true);
        mostrar(progressoMoedas, true);
        mostrar(recarregarMoedas, false);
        avisoMoedas.setText("Carregando criptomoedas e cotações...");

        Long usuarioId = perfil.getId();
        consultaMoedas = MoedasUi.executar(() -> MoedasUi.consultar(contexto, usuarioId),
                moedas -> {
                    if (!painelAtivo()) return;
                    finalizarMoedas();
                    grade.getChildren().setAll(moedas.stream().map(this::criarCard).toList());
                    mostrar(grade, !moedas.isEmpty());
                    dimensionarCards();
                    mostrar(estadoMoedas, moedas.isEmpty());
                    avisoMoedas.setText("Nenhuma criptomoeda cadastrada.");
                },
                erro -> {
                    if (!painelAtivo()) return;
                    finalizarMoedas();
                    grade.getChildren().clear();
                    avisoMoedas.setText("Não foi possível carregar criptomoedas, cotações e favoritos do PostgreSQL.");
                    mostrar(recarregarMoedas, true);
                });
    }

    private void finalizarMoedas() {
        consultaMoedas = null;
        novaMoeda.setDisable(false);
        mostrar(progressoMoedas, false);
    }

    private StackPane criarCard(MoedasUi.Moeda moeda) {
        Criptomoeda cripto = moeda.cripto();
        String simbolo = cripto.getSimbolo();
        Label avatar = MoedasUi.avatar(simbolo);
        Label codigo = Modal.rotulo(simbolo, "card-titulo");
        Label nome = Modal.rotulo(cripto.getNome(), "card-descricao");
        HBox identificacao = new HBox(7, codigo, nome);
        identificacao.setAlignment(Pos.BASELINE_LEFT);
        String preco = moeda.cotacao() == null ? "Sem cotação registrada"
                : NumberFormat.getCurrencyInstance(PT_BR).format(moeda.cotacao().getPreco());
        Label cotacao = Modal.rotulo(preco, "dashboard-cotacao");
        if (moeda.cotacao() == null) cotacao.getStyleClass().add("card-descricao");
        VBox informacoes = new VBox(12, avatar, identificacao, cotacao);
        informacoes.setFillWidth(true);
        VBox.setMargin(identificacao, new Insets(9, 0, 0, 0));
        Button detalhes = new Button();
        detalhes.setGraphic(informacoes);
        detalhes.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        detalhes.setAccessibleText("Abrir " + simbolo + ", " + cripto.getNome() + ". " + preco);
        detalhes.setTooltip(new Tooltip(simbolo + " · " + cripto.getNome()));
        detalhes.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        detalhes.getStyleClass().add("dashboard-detalhes-moeda");
        detalhes.setOnAction(evento -> aplicacao.navegar(Pagina.COTACOES,
                tela -> ((CotacoesController) tela).prepararMoeda(cripto.getId())));
        Button estrela = Icone.FAVORITAR.botao("Favorito");
        estrela.getStyleClass().add("dashboard-favorito");
        StackPane.setAlignment(estrela, Pos.TOP_RIGHT);
        StackPane.setMargin(estrela, new Insets(16, 16, 0, 0));
        configurarEstrela(estrela, moeda);

        StackPane card = new StackPane(detalhes, estrela);
        card.getStyleClass().add("dashboard-moeda");
        card.setMinWidth(0);
        card.setPrefHeight(162);
        return card;
    }

    private void configurarEstrela(Button estrela, MoedasUi.Moeda moeda) {
        MoedasUi.configurarEstrela(estrela, moeda.cripto(), moeda.favoritoId(), () -> alternarFavorito(estrela, moeda));
    }

    private void alternarFavorito(Button estrela, MoedasUi.Moeda moeda) {
        Long usuarioId = perfil.getId();
        estrela.setDisable(true);
        MoedasUi.executar(() -> MoedasUi.alternarFavorito(contexto, usuarioId, moeda), id -> {
            if (!painelAtivo()) return;
            configurarEstrela(estrela, new MoedasUi.Moeda(moeda.cripto(), moeda.cotacao(), id));
            estrela.setDisable(false);
        }, erro -> {
            if (!painelAtivo()) return;
            estrela.setDisable(false);
            notificar(Notificacoes.Tipo.ERRO, "Favorito não atualizado",
                    "Não foi possível salvar a alteração. As estrelas serão recarregadas.");
            carregarMoedas();
        });
    }

    @FXML
    private void cadastrarMoeda() {
        MoedasUi.formulario(rolagem.getScene().getWindow(), contexto, null, this::painelAtivo, moeda -> {
            notificar(Notificacoes.Tipo.SUCESSO, "Criptomoeda cadastrada", moeda.getSimbolo());
            carregarMoedas();
        });
    }

    private <T> Task<T> executar(Executor executor, Callable<T> trabalho, Consumer<T> sucesso,
                                 Consumer<Throwable> falha) {
        Task<T> tarefa = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabalho.call();
            }
        };
        tarefa.setOnSucceeded(evento -> {
            if (painelAtivo()) sucesso.accept(tarefa.getValue());
        });
        tarefa.setOnFailed(evento -> {
            if (painelAtivo()) falha.accept(tarefa.getException());
        });
        executor.execute(tarefa);
        return tarefa;
    }

    private boolean painelAtivo() {
        return rolagem.getScene() != null && aplicacao.getContexto() == contexto && contexto.getUsuarioAtivo() == perfil;
    }

    private void notificar(Notificacoes.Tipo tipo, String titulo, String mensagem) {
        aplicacao.notificacoes().mostrar(tipo, titulo, mensagem);
    }

    private void organizarSaldo(double largura) {
        double necessaria = painelSaldo.snappedLeftInset() + painelSaldo.snappedRightInset()
                + 300 + atalhos.prefWidth(-1);
        boolean empilhar = largura < necessaria;
        if (empilhar && painelSaldo.getBottom() == null) {
            painelSaldo.setRight(null);
            painelSaldo.setBottom(atalhos);
        } else if (!empilhar && painelSaldo.getRight() == null) {
            painelSaldo.setBottom(null);
            painelSaldo.setRight(atalhos);
        }
        atalhos.pseudoClassStateChanged(EMPILHADO, empilhar);
        BorderPane.setAlignment(resumoSaldo, Pos.CENTER_LEFT);
        atalhos.setAlignment(empilhar ? Pos.CENTER_LEFT : Pos.BOTTOM_RIGHT);
    }

    private void dimensionarCards() {
        double largura = grade.getWidth();
        double intervalo = grade.getHgap();
        int colunas = Math.max(1, Math.min(4, (int) ((largura + intervalo) / (200 + intervalo))));
        double larguraCard = Math.max(0, Math.floor((largura - (colunas - 1) * intervalo) / colunas));
        for (Node no : grade.getChildren()) {
            ((Region) no).setPrefWidth(larguraCard);
        }
    }

    private static void mostrar(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);
    }

    private static Thread thread(Runnable acao, String nome) {
        Thread thread = new Thread(acao, nome);
        thread.setDaemon(true);
        return thread;
    }

    record SaldoPortfolio(BigDecimal total, int carteiras, int consultadas, boolean anvilIndisponivel) {}
}
