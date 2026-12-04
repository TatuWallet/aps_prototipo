package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.config.ConfiguracaoAplicacao;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.IOException;
import java.sql.Connection;
import java.util.EnumMap;
import java.util.Map;

/**
 * Controller da janela principal: mantém a sidebar fixa, o cabeçalho com o título da página,
 * a área central de conteúdo e a barra inferior com os indicadores de conexão.
 *
 * <p>A navegação é centralizada: cada clique na sidebar substitui o conteúdo central por
 * outro FXML, injeta a referência desta janela nos controllers das telas e destaca o item
 * ativo. Nenhuma regra de negócio ou acesso a banco acontece aqui — apenas a verificação
 * de disponibilidade das conexões, executada em thread separada para não bloquear a UI.</p>
 */
public class AplicacaoController {

    private static final String ESTILO_NAV_ATIVO = "nav-botao-ativo";
    private static final String CLASSE_INDICADOR = "indicador";

    @FXML
    private Label tituloPagina;
    @FXML private Label usuarioAtivo;
    @FXML
    private Label subtituloPagina;
    @FXML
    private StackPane areaConteudo;

    @FXML
    private Button botaoDashboard;
    @FXML
    private Button botaoUsuarios;
    @FXML
    private Button botaoCarteiras;
    @FXML
    private Button botaoSaldos;
    @FXML
    private Button botaoTransacoes;
    @FXML
    private Button botaoCotacoes;
    @FXML
    private Button botaoMovimentacoes;
    @FXML
    private Button botaoFavoritos;

    @FXML
    private Region pontoBanco;
    @FXML
    private Region pontoAnvil;
    @FXML
    private Label rotuloBanco;
    @FXML
    private Label rotuloAnvil;
    @FXML
    private Label detalheAnvil;
    @FXML
    private Button botaoVerificarConexoes;

    private final ConfiguracaoAplicacao configuracao = ConfiguracaoAplicacao.carregar();
    private ContextoAplicacao contexto = new ContextoAplicacao(configuracao);
    private final Map<Pagina, Button> botoesNavegacao = new EnumMap<>(Pagina.class);

    private Pagina paginaAtual;
    private boolean verificandoConexoes;

    @FXML
    public void initialize() {
        botoesNavegacao.put(Pagina.DASHBOARD, botaoDashboard);
        botoesNavegacao.put(Pagina.USUARIOS, botaoUsuarios);
        botoesNavegacao.put(Pagina.CARTEIRAS, botaoCarteiras);
        botoesNavegacao.put(Pagina.SALDOS, botaoSaldos);
        botoesNavegacao.put(Pagina.TRANSACOES, botaoTransacoes);
        botoesNavegacao.put(Pagina.COTACOES, botaoCotacoes);
        botoesNavegacao.put(Pagina.MOVIMENTACOES_FIAT, botaoMovimentacoes);
        botoesNavegacao.put(Pagina.FAVORITOS, botaoFavoritos);

        botoesNavegacao.forEach((pagina, botao) -> botao.setOnAction(evento -> navegar(pagina)));

        detalheAnvil.setText("Nó Anvil: " + contexto.getAnvilClient().getRpcUrl());

        atualizarUsuarioAtivo();

        exibirAcesso();
    }

    public void setContexto(ContextoAplicacao contexto) { this.contexto = contexto; }

    public ContextoAplicacao getContexto() {
        return contexto;
    }

    @FXML private void aoTrocarConta() {
        contexto.sair();
        atualizarUsuarioAtivo();
        exibirAcesso();
    }

    private void exibirAcesso() {
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("/fxml/LoginView.fxml"));
            Parent raiz = carregador.load();
            LoginController login = carregador.getController();
            login.setAplicacao(this);
            areaConteudo.getChildren().setAll(raiz);
            tituloPagina.setText("Acesso");
            subtituloPagina.setText("Escolha sua conta para continuar");
            paginaAtual = null;
            destacarItemAtivo(null);
        } catch (IOException e) {
            exibirFalhaAcesso(e);
        }
    }

    public void entrarComo(br.edu.ifpb.tatuwallet.model.Usuario usuario) {
        contexto.entrar(usuario);
        atualizarUsuarioAtivo();
        atualizarIndicadoresConexao();
        navegar(Pagina.DASHBOARD);
    }

    private void atualizarUsuarioAtivo() {
        if (usuarioAtivo != null) {
            var usuario = contexto.getUsuarioAtivo();
            usuarioAtivo.setText(usuario == null ? "" : usuario.getNome() + " · " + usuario.getEmail());
        }
    }

    private void exibirFalhaAcesso(Exception erro) {
        Label mensagem = new Label("Não foi possível abrir a tela de acesso: " + erro.getMessage());
        mensagem.getStyleClass().add("texto-erro");
        areaConteudo.getChildren().setAll(mensagem);
    }

    /**
     * Substitui o conteúdo central pela página informada.
     *
     * @param pagina página de destino; ignorada se já estiver exibida
     */
    public void navegar(Pagina pagina) {
        if (contexto.getUsuarioAtivo() == null || pagina == null || pagina == paginaAtual) {
            return;
        }
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource(pagina.getRecursoFxml()));
            Parent raiz = carregador.load();

            Object controller = carregador.getController();
            if (controller instanceof PlaceholderController placeholder) {
                placeholder.configurar(pagina);
            }
            if (controller instanceof TelaController tela) {
                tela.setAplicacao(this);
                tela.aoAbrir();
            }

            areaConteudo.getChildren().setAll(raiz);
            tituloPagina.setText(pagina.getTitulo());
            subtituloPagina.setText(pagina.getSubtitulo());
            paginaAtual = pagina;

            destacarItemAtivo(pagina);
            animarEntrada(raiz);
        } catch (IOException e) {
            exibirFalhaAoCarregar(pagina, e);
        }
    }

    @FXML
    private void aoVerificarConexoes() {
        atualizarIndicadoresConexao();
    }

    private void destacarItemAtivo(Pagina pagina) {
        botoesNavegacao.values().forEach(botao -> botao.getStyleClass().remove(ESTILO_NAV_ATIVO));
        Button ativo = botoesNavegacao.get(pagina);
        if (ativo != null && !ativo.getStyleClass().contains(ESTILO_NAV_ATIVO)) {
            ativo.getStyleClass().add(ESTILO_NAV_ATIVO);
        }
    }

    private void animarEntrada(Parent raiz) {
        FadeTransition aparecer = new FadeTransition(Duration.millis(180), raiz);
        aparecer.setFromValue(0.0);
        aparecer.setToValue(1.0);

        TranslateTransition subir = new TranslateTransition(Duration.millis(180), raiz);
        subir.setFromY(10);
        subir.setToY(0);

        new ParallelTransition(aparecer, subir).play();
    }

    private void exibirFalhaAoCarregar(Pagina pagina, Exception erro) {
        Label aviso = new Label("Não foi possível carregar a página " + pagina.getTitulo() + ".");
        aviso.getStyleClass().add("texto-erro");
        Label detalhe = new Label(erro.getMessage() == null ? erro.toString() : erro.getMessage());
        detalhe.getStyleClass().add("texto-mudo");
        detalhe.setWrapText(true);

        VBox caixa = new VBox(8, aviso, detalhe);
        caixa.getStyleClass().add("card");
        caixa.setMaxWidth(560);
        areaConteudo.getChildren().setAll(caixa);
        tituloPagina.setText(pagina.getTitulo());
        subtituloPagina.setText(pagina.getSubtitulo());
        paginaAtual = pagina;
        destacarItemAtivo(pagina);
    }

    /**
     * Consulta o PostgreSQL e o Anvil em segundo plano e, ao final, atualiza os indicadores
     * da barra de status na thread da interface.
     */
    public void atualizarIndicadoresConexao() {
        if (verificandoConexoes) {
            return;
        }
        verificandoConexoes = true;
        botaoVerificarConexoes.setDisable(true);
        aplicarEstado(pontoBanco, rotuloBanco, "PostgreSQL", "verificando");
        aplicarEstado(pontoAnvil, rotuloAnvil, "Anvil", "verificando");

        Task<boolean[]> tarefa = new Task<>() {
            @Override
            protected boolean[] call() {
                return new boolean[]{bancoDisponivel(), anvilDisponivel()};
            }
        };

        tarefa.setOnSucceeded(evento -> finalizarVerificacao(tarefa.getValue()));
        tarefa.setOnFailed(evento -> finalizarVerificacao(new boolean[]{false, false}));

        Thread thread = new Thread(tarefa, "verificacao-conexoes");
        thread.setDaemon(true);
        thread.start();
    }

    private void finalizarVerificacao(boolean[] resultado) {
        boolean banco = resultado != null && resultado.length > 0 && resultado[0];
        boolean anvil = resultado != null && resultado.length > 1 && resultado[1];

        aplicarEstado(pontoBanco, rotuloBanco, "PostgreSQL", banco ? "ok" : "erro");
        aplicarEstado(pontoAnvil, rotuloAnvil, "Anvil", anvil ? "ok" : "erro");

        verificandoConexoes = false;
        botaoVerificarConexoes.setDisable(false);
    }

    private void aplicarEstado(Region ponto, Label rotulo, String nome, String estado) {
        ponto.getStyleClass().removeAll(CLASSE_INDICADOR + "-ok",
                CLASSE_INDICADOR + "-erro",
                CLASSE_INDICADOR + "-verificando");
        ponto.getStyleClass().add(CLASSE_INDICADOR + "-" + estado);

        rotulo.getStyleClass().removeAll("status-ok", "status-erro", "status-verificando");
        rotulo.getStyleClass().add("status-" + estado);
        rotulo.setText(switch (estado) {
            case "ok" -> nome + ": conectado";
            case "erro" -> nome + ": indisponível";
            default -> nome + ": verificando...";
        });
    }

    private boolean bancoDisponivel() {
        try (Connection conexao = ConnectionFactory.getConnection()) {
            return conexao != null && !conexao.isClosed();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean anvilDisponivel() {
        try {
            return contexto.getAnvilClient().estaDisponivel();
        } catch (Exception e) {
            return false;
        }
    }
}
