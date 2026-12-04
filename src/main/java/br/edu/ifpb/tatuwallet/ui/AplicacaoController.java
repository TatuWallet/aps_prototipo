package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.config.ConfiguracaoAplicacao;
import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.sql.Connection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Coordena a seleção de perfil local, a navegação e o estado das conexões. */
public class AplicacaoController {
    private static final PseudoClass PAGINA_ATIVA = PseudoClass.getPseudoClass("pagina-ativa");
    private static final double LARGURA_CABECALHO_COMPLETO = 850;

    @FXML private ScrollPane acesso;
    @FXML private BorderPane estruturaInterna;
    @FXML private StackPane areaConteudo;
    @FXML private VBox areaNotificacoes;
    @FXML private HBox acoesCabecalho;
    @FXML private VBox identificacaoUsuario;
    @FXML private Label tituloPagina, subtituloPagina;
    @FXML private Label avatarUsuario, nomeUsuario, emailUsuario;
    @FXML private Button botaoDashboard, botaoPerfil, botaoCarteiras,
            botaoTransacoes, botaoCotacoes, botaoMovimentacoes;
    @FXML private Region pontoBanco, pontoAnvil;
    @FXML private Label rotuloBanco, rotuloAnvil, detalheAnvil;
    @FXML private Button botaoVerificarConexoes;

    private ContextoAplicacao contexto = new ContextoAplicacao(ConfiguracaoAplicacao.carregar());
    private final Map<Pagina, Button> botoesNavegacao = new EnumMap<>(Pagina.class);
    private Pagina paginaAtual;
    private CotacoesController criptomoedas;
    private Task<Boolean> verificacaoAnvil, verificacaoBanco;
    private Notificacoes notificacoes;
    private LoginController login;

    private enum Estado { VERIFICANDO, OK, ERRO }

    @FXML
    public void initialize() {
        vincular(Pagina.DASHBOARD, botaoDashboard, Icone.INICIO);
        vincular(Pagina.CARTEIRAS, botaoCarteiras, Icone.CARTEIRA);
        vincular(Pagina.TRANSACOES, botaoTransacoes, Icone.TRANSACOES);
        vincular(Pagina.COTACOES, botaoCotacoes, Icone.MOEDAS);
        vincular(Pagina.MOVIMENTACOES_FIAT, botaoMovimentacoes, Icone.FIAT);
        botaoPerfil.setOnAction(evento -> abrirMeuPerfil());
        botaoPerfil.setTooltip(new Tooltip("Meu perfil"));
        botaoPerfil.setAccessibleText("Meu perfil");
        botaoVerificarConexoes.setGraphic(Icone.ATUALIZAR.criar());
        botaoVerificarConexoes.setTooltip(new Tooltip("Verificar Anvil e PostgreSQL"));
        notificacoes = new Notificacoes(areaNotificacoes);
        areaConteudo.widthProperty().addListener((prop, antes, depois) -> ajustarIdentificacaoUsuario());
        exibirAcesso();
    }

    private void vincular(Pagina pagina, Button botao, Icone icone) {
        botoesNavegacao.put(pagina, botao);
        botao.setGraphic(icone.criar());
        botao.setOnAction(evento -> navegar(pagina));
    }

    public void setContexto(ContextoAplicacao contexto) {
        this.contexto = contexto;
    }

    public ContextoAplicacao getContexto() {
        return contexto;
    }

    Notificacoes notificacoes() {
        return notificacoes;
    }

    @FXML
    private void aoTrocarConta() {
        contexto.sair();
        encerrar();
        areaConteudo.getChildren().clear();
        definirAcoesCabecalho();
        paginaAtual = null;
        criptomoedas = null;
        exibirAcesso();
    }

    private void exibirAcesso() {
        estruturaInterna.setVisible(false);
        estruturaInterna.setManaged(false);
        acesso.setManaged(true);
        acesso.setVisible(true);
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("/fxml/LoginView.fxml"));
            acesso.setContent(carregador.load());
            login = carregador.getController();
            login.setAplicacao(this);
            login.aoAbrir();
        } catch (IOException erro) {
            Label aviso = new Label("Não foi possível abrir a tela de acesso.");
            aviso.setWrapText(true);
            aviso.getStyleClass().add("texto-erro");
            acesso.setContent(new StackPane(aviso));
        }
    }

    public void entrarComo(Usuario usuario) {
        contexto.entrar(usuario);
        encerrarAcesso();
        atualizarUsuarioAtivo();
        detalheAnvil.setText(contexto.getAnvilClient().getRpcUrl());
        acesso.setVisible(false);
        acesso.setManaged(false);
        acesso.setContent(null);
        estruturaInterna.setManaged(true);
        estruturaInterna.setVisible(true);
        atualizarIndicadoresConexao();
        navegar(Pagina.DASHBOARD);
        botaoDashboard.requestFocus();
    }

    void atualizarUsuarioAtivo() {
        Usuario usuario = contexto.getUsuarioAtivo();
        if (usuario == null) {
            return;
        }
        String nome = usuario.getNome();
        String email = usuario.getEmail();
        avatarUsuario.setText(iniciais(nome));
        nomeUsuario.setText(nome);
        emailUsuario.setText(email);
        String identificacao = "Meu perfil. " + nome + ", " + email;
        botaoPerfil.setTooltip(new Tooltip(nome + "\n" + email + "\nAbrir Meu perfil"));
        botaoPerfil.setAccessibleText(identificacao);
    }

    static String iniciais(String nome) {
        String[] partes = nome.replaceAll("(?U)\\s+", " ").strip().split(" ");
        String iniciais = primeiraLetra(partes[0]);
        if (partes.length > 1) {
            iniciais += primeiraLetra(partes[partes.length - 1]);
        }
        return iniciais.toUpperCase(Locale.ROOT);
    }

    private static String primeiraLetra(String texto) {
        return texto.isEmpty() ? "" : texto.substring(0, texto.offsetByCodePoints(0, 1));
    }

    private void abrirMeuPerfil() {
        Usuario ativo = contexto.getUsuarioAtivo();
        if (ativo == null) return;

        FormularioUsuario campos = new FormularioUsuario(ativo.getNome(), ativo.getEmail());
        Label avatar = new Label(iniciais(ativo.getNome()));
        avatar.getStyleClass().add("perfil-avatar");
        Label nome = Modal.rotulo(ativo.getNome(), "perfil-nome");
        Label email = Modal.rotulo(ativo.getEmail(), "perfil-email");
        Label local = Modal.rotulo("Perfil local", "texto-mudo");
        VBox identificacao = new VBox(4, nome, email, local);
        HBox resumo = new HBox(12, avatar, identificacao);
        resumo.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        resumo.getStyleClass().add("perfil-resumo-modal");
        VBox formulario = new VBox(18, resumo, campos.raiz());

        Button trocar = new Button("Trocar conta");
        trocar.getStyleClass().add("btn-ghost");
        Modal.formulario(janela(), "Meu perfil", "Gerenciar conta", formulario,
                "Salvar alterações", trocar, fecharModal -> {
                    boolean alterado = !campos.nome().getText().trim().equals(ativo.getNome())
                            || !campos.email().getText().trim().equalsIgnoreCase(ativo.getEmail());
                    if (alterado && !Modal.confirmar(campos.raiz().getScene().getWindow(), "Descartar alterações?",
                            "Se trocar de conta agora, os dados digitados não serão salvos.",
                            null, "Descartar alterações", true)) {
                        return;
                    }
                    fecharModal.run();
                    Platform.runLater(this::aoTrocarConta);
                }, resposta -> salvarPerfilAtivo(ativo, campos, resposta));
    }

    private void salvarPerfilAtivo(Usuario usuarioInicial, FormularioUsuario campos, Modal.Resposta resposta) {
        String nome = campos.nome().getText();
        String email = campos.email().getText();
        if (nome.isBlank()) {
            resposta.falhar("Informe seu nome.");
            campos.nome().requestFocus();
            return;
        }
        if (email.isBlank()) {
            resposta.falhar("Informe seu e-mail.");
            campos.email().requestFocus();
            return;
        }
        if (nome.trim().equals(usuarioInicial.getNome())
                && email.trim().equalsIgnoreCase(usuarioInicial.getEmail())) {
            resposta.concluir();
            return;
        }

        ContextoAplicacao contextoDaOperacao = contexto;
        Long id = usuarioInicial.getId();
        Task<Usuario> tarefa = new Task<>() {
            @Override protected Usuario call() {
                return contextoDaOperacao.getUsuarioService().alterar(id, nome, email);
            }
        };
        tarefa.setOnSucceeded(evento -> {
            Usuario atualizado = tarefa.getValue();
            Usuario ativoAgora = contextoDaOperacao.getUsuarioAtivo();
            if (contexto == contextoDaOperacao && ativoAgora != null && id.equals(ativoAgora.getId())
                    && contextoDaOperacao.atualizarUsuarioAtivo(atualizado)) {
                atualizarUsuarioAtivo();
                notificacoes.mostrar(Notificacoes.Tipo.SUCESSO, "Perfil atualizado", "As alterações foram salvas.");
            }
            resposta.concluir();
        });
        tarefa.setOnFailed(evento -> {
            Throwable falha = tarefa.getException();
            if (falha instanceof ValidacaoException) {
                resposta.falhar(Dialogos.mensagemDeErro(falha));
            } else if (falha instanceof RegistroDuplicadoException) {
                resposta.falhar("Este e-mail já está cadastrado.");
            } else if (falha instanceof RegistroNaoEncontradoException) {
                resposta.falhar("Este perfil não está mais disponível. Troque de conta e tente novamente.");
            } else {
                resposta.falhar("Não foi possível salvar as alterações. Verifique a conexão com o PostgreSQL e tente novamente.");
            }
        });
        Thread thread = new Thread(tarefa, "perfil-salvar");
        thread.setDaemon(true);
        thread.start();
    }

    private javafx.stage.Window janela() {
        return estruturaInterna.getScene() == null ? null : estruturaInterna.getScene().getWindow();
    }

    public void navegar(Pagina pagina) {
        if (pagina == Pagina.COTACOES && criptomoedas != null) {
            criptomoedas.voltar();
            return;
        }
        navegar(pagina, tela -> {});
    }

    void navegar(Pagina pagina, Consumer<TelaController> preparar) {
        if (pagina == Pagina.FAVORITOS) {
            if (criptomoedas != null) criptomoedas.mostrarFavoritas();
            else navegar(Pagina.COTACOES, tela -> {
                ((CotacoesController) tela).mostrarFavoritas();
                preparar.accept(tela);
            });
            return;
        }
        if (pagina == Pagina.SALDOS) {
            navegar(Pagina.CARTEIRAS, preparar);
            return;
        }
        if (contexto.getUsuarioAtivo() == null || pagina == null || pagina == paginaAtual) {
            return;
        }
        definirAcoesCabecalho();
        criptomoedas = null;
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource(pagina.getRecursoFxml()));
            Parent raiz = carregador.load();
            mostrarConteudo(raiz);
            if (carregador.getController() instanceof PlaceholderController placeholder) {
                placeholder.configurar(pagina);
            }
            if (carregador.getController() instanceof TelaController tela) {
                if (tela instanceof CotacoesController catalogo) criptomoedas = catalogo;
                tela.setAplicacao(this);
                preparar.accept(tela);
                tela.aoAbrir();
            }
        } catch (IOException erro) {
            Label aviso = new Label("Não foi possível carregar a página " + pagina.getTitulo() + ".");
            aviso.getStyleClass().add("texto-erro");
            Label detalhe = new Label(erro.getMessage());
            detalhe.setWrapText(true);
            detalhe.getStyleClass().add("texto-mudo");
            VBox caixa = new VBox(8, aviso, detalhe);
            caixa.getStyleClass().add("card");
            mostrarConteudo(caixa);
        }
        tituloPagina.setText(pagina.getTitulo());
        subtituloPagina.setText(pagina.getSubtitulo());
        paginaAtual = pagina;
        ajustarIdentificacaoUsuario();
        botoesNavegacao.forEach((destino, botao) -> botao.pseudoClassStateChanged(PAGINA_ATIVA, destino == pagina));
    }

    private void ajustarIdentificacaoUsuario() {
        boolean mostrar = areaConteudo.getWidth() >= LARGURA_CABECALHO_COMPLETO;
        identificacaoUsuario.setManaged(mostrar);
        identificacaoUsuario.setVisible(mostrar);
    }

    void definirAcoesCabecalho(Node... acoes) {
        acoesCabecalho.getChildren().setAll(acoes);
        acoesCabecalho.setManaged(acoes.length > 0);
        acoesCabecalho.setVisible(acoes.length > 0);
    }

    private void mostrarConteudo(Parent raiz) {
        if (raiz instanceof ScrollPane) {
            areaConteudo.getChildren().setAll(raiz);
            return;
        }
        ScrollPane rolagem = new ScrollPane(raiz);
        rolagem.setFitToWidth(true);
        rolagem.setFitToHeight(true);
        areaConteudo.getChildren().setAll(rolagem);
    }

    @FXML
    private void aoVerificarConexoes() {
        atualizarIndicadoresConexao();
    }

    public void atualizarIndicadoresConexao() {
        if (verificacaoAnvil != null || verificacaoBanco != null) {
            return;
        }
        aplicarEstado(pontoAnvil, rotuloAnvil, "", Estado.VERIFICANDO);
        aplicarEstado(pontoBanco, rotuloBanco, "PostgreSQL · ", Estado.VERIFICANDO);
        botaoVerificarConexoes.setDisable(true);
        verificacaoAnvil = iniciarVerificacao("verificacao-anvil", contexto.getAnvilClient()::estaDisponivel,
                estado -> {
                    verificacaoAnvil = null;
                    aplicarEstado(pontoAnvil, rotuloAnvil, "", estado);
                    botaoVerificarConexoes.setDisable(verificacaoBanco != null);
                });
        verificacaoBanco = iniciarVerificacao("verificacao-postgresql", () -> {
            try (Connection conexao = ConnectionFactory.getConnectionParaVerificacao()) {
                return conexao != null && !conexao.isClosed();
            }
        }, estado -> {
            verificacaoBanco = null;
            aplicarEstado(pontoBanco, rotuloBanco, "PostgreSQL · ", estado);
            botaoVerificarConexoes.setDisable(verificacaoAnvil != null);
        });
    }

    private static Task<Boolean> iniciarVerificacao(String nome, Callable<Boolean> consulta, Consumer<Estado> exibir) {
        Task<Boolean> tarefa = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                return consulta.call();
            }
        };
        tarefa.setOnSucceeded(evento -> exibir.accept(tarefa.getValue() ? Estado.OK : Estado.ERRO));
        tarefa.setOnFailed(evento -> exibir.accept(Estado.ERRO));
        tarefa.setOnCancelled(evento -> exibir.accept(Estado.ERRO));
        Thread thread = new Thread(tarefa, nome);
        thread.setDaemon(true);
        thread.start();
        return tarefa;
    }

    private static void aplicarEstado(Region ponto, Label rotulo, String prefixo, Estado estado) {
        ponto.getStyleClass().setAll("indicador", "indicador-" + estado.name().toLowerCase(Locale.ROOT));
        rotulo.setText(prefixo + switch (estado) {
            case OK -> prefixo.isEmpty() ? "Conectada" : "Conectado";
            case ERRO -> "Indisponível";
            case VERIFICANDO -> "Verificando";
        });
    }

    void encerrar() {
        encerrarAcesso();
        cancelar(verificacaoAnvil);
        cancelar(verificacaoBanco);
        verificacaoAnvil = null;
        verificacaoBanco = null;
        notificacoes.limpar();
    }

    private void encerrarAcesso() {
        if (login != null) {
            login.encerrar();
            login = null;
        }
    }

    private static void cancelar(Task<?> tarefa) {
        if (tarefa != null) {
            tarefa.setOnSucceeded(null);
            tarefa.setOnFailed(null);
            tarefa.setOnCancelled(null);
            tarefa.cancel();
        }
    }
}
