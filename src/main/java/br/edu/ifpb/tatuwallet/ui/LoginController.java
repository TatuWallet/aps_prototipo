package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.IntegridadeReferencialException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.UsuarioService;
import br.edu.ifpb.tatuwallet.service.VinculosUsuario;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Acesso local por seleção de perfil ou cadastro de usuário. */
public class LoginController implements TelaController {
    private static final int COLUNAS = 2;
    private static final int ALTURA_PERFIL = 62;
    private static final PseudoClass COMPACTO = PseudoClass.getPseudoClass("compacto");
    private static final PseudoClass ALTERNADO = PseudoClass.getPseudoClass("alternado");

    @FXML private StackPane fundoAcesso, molduraBanner;
    @FXML private ImageView logo, banner;
    @FXML private ScrollPane rolagemPerfis;
    @FXML private GridPane gradePerfis;
    @FXML private VBox estadoPerfis;
    @FXML private Label rotuloPerfis, erroNome, erroEmail;
    @FXML private TextField campoNome, campoEmail;
    @FXML private Button botaoEntrar, botaoCriar, botaoTentar;

    private final ToggleGroup selecao = new ToggleGroup();
    private AplicacaoController aplicacao;
    private Task<?> tarefaAtiva;
    private boolean perfisDisponiveis;

    @FXML
    public void initialize() {
        logo.setImage(logoSemFundo(logo.getImage()));
        fundoAcesso.widthProperty().addListener((obs, antigo, novo) -> atualizarEspacamento());
        fundoAcesso.heightProperty().addListener((obs, antigo, novo) -> atualizarEspacamento());
        banner.fitWidthProperty().bind(molduraBanner.widthProperty());
        double proporcaoBanner = banner.getImage().getHeight() / banner.getImage().getWidth();
        molduraBanner.prefHeightProperty().bind(molduraBanner.widthProperty().multiply(proporcaoBanner));
        Rectangle recorte = new Rectangle();
        recorte.setArcWidth(32);
        recorte.setArcHeight(32);
        recorte.widthProperty().bind(molduraBanner.widthProperty());
        recorte.heightProperty().bind(molduraBanner.heightProperty());
        molduraBanner.setClip(recorte);

        Node seta = Icone.VOLTAR.criar();
        seta.setRotate(180);
        botaoEntrar.setGraphic(seta);
        selecao.selectedToggleProperty().addListener((obs, anterior, atual) -> atualizarControles());
        campoNome.textProperty().addListener((obs, anterior, atual) -> erro(erroNome, ""));
        campoEmail.textProperty().addListener((obs, anterior, atual) -> erro(erroEmail, ""));
    }

    private static Image logoSemFundo(Image original) {
        var leitor = original.getPixelReader();
        var logo = new WritableImage(leitor, (int) original.getWidth(), (int) original.getHeight());
        var escritor = logo.getPixelWriter();
        // O PNG original tem um fundo opaco uniforme. Preserve as cores do mascote e do texto.
        int fundo = leitor.getArgb(0, 0);
        for (int y = 0; y < original.getHeight(); y++) {
            for (int x = 0; x < original.getWidth(); x++) {
                if (leitor.getArgb(x, y) == fundo) {
                    escritor.setArgb(x, y, 0);
                }
            }
        }
        return logo;
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
    }

    @Override
    public void aoAbrir() {
        carregarUsuarios(null);
    }

    void encerrar() {
        aplicacao = null;
        if (tarefaAtiva != null) {
            tarefaAtiva.cancel();
            tarefaAtiva = null;
        }
    }

    @FXML
    private void aoTentarNovamente() {
        carregarUsuarios(campoNome);
    }

    @FXML
    private void aoEntrar() {
        Usuario usuario = perfilSelecionado();
        if (!disponivel() || usuario == null) {
            return;
        }
        botaoEntrar.setText("Entrando…");
        executar(servico -> servico.buscarPorId(usuario.getId()), aplicacao::entrarComo,
                falha -> falhaPerfil("Não foi possível entrar", falha, botaoEntrar));
    }

    @FXML
    private void aoCriarConta() {
        if (!disponivel()) {
            return;
        }
        String nome = campoNome.getText();
        String email = campoEmail.getText();
        erro(erroNome, nome.isBlank() ? "Informe seu nome." : "");
        erro(erroEmail, email.isBlank() ? "Informe seu e-mail." : "");
        if (nome.isBlank() || email.isBlank()) {
            (nome.isBlank() ? campoNome : campoEmail).requestFocus();
            return;
        }
        botaoCriar.setText("Criando conta…");
        executar(servico -> servico.inserir(nome, email), usuario -> {
            AplicacaoController destino = aplicacao;
            destino.entrarComo(usuario);
            destino.notificacoes().mostrar(Notificacoes.Tipo.SUCESSO, "Conta criada",
                    "Seu perfil já está selecionado.");
        }, falha -> {
            if (falha instanceof ValidacaoException || falha instanceof RegistroDuplicadoException) {
                erro(erroEmail, mensagemDeFormulario(falha));
                campoEmail.requestFocus();
            } else {
                falhaPerfil("Não foi possível criar a conta", falha, botaoCriar);
            }
        });
    }

    private void carregarUsuarios(Node focoAlternativo) {
        if (aplicacao == null || tarefaAtiva != null) {
            return;
        }
        perfisDisponiveis = false;
        exibirEstado("Carregando perfis…", false, false);
        executar(UsuarioService::listar, usuarios -> {
            perfisDisponiveis = true;
            preencherPerfis(usuarios, focoAlternativo);
        }, falha -> exibirEstado("Não foi possível carregar os perfis do PostgreSQL.", true, true));
    }

    private void preencherPerfis(List<Usuario> usuarios, Node focoAlternativo) {
        Usuario selecionado = perfilSelecionado();
        gradePerfis.getChildren().clear();
        selecao.getToggles().clear();
        ToggleButton botaoSelecionado = null;
        for (int i = 0; i < usuarios.size(); i++) {
            Usuario usuario = usuarios.get(i);
            StackPane cartao = criarPerfil(usuario, i);
            gradePerfis.add(cartao, i % COLUNAS, i / COLUNAS);
            if (usuario.equals(selecionado)) {
                botaoSelecionado = (ToggleButton) cartao.getChildren().get(0);
            }
        }
        selecao.selectToggle(botaoSelecionado);
        int linhasVisiveis = Math.min(2, (usuarios.size() + COLUNAS - 1) / COLUNAS);
        rolagemPerfis.setPrefViewportHeight(linhasVisiveis * ALTURA_PERFIL
                + Math.max(0, linhasVisiveis - 1) * gradePerfis.getVgap());
        exibirEstado(usuarios.isEmpty() ? "Ainda não há perfis. Crie sua primeira conta abaixo." : "", false, false);
        atualizarControles();
        if (focoAlternativo != null) {
            Node destino = botaoSelecionado == null ? focoAlternativo : botaoSelecionado;
            destino.requestFocus();
        }
    }

    private StackPane criarPerfil(Usuario usuario, int indice) {
        Label avatar = new Label(AplicacaoController.iniciais(usuario.getNome()));
        avatar.getStyleClass().add("perfil-avatar");
        Label nome = new Label(usuario.getNome());
        nome.getStyleClass().add("perfil-nome");
        Label email = new Label(usuario.getEmail());
        email.getStyleClass().add("perfil-email");
        VBox textos = new VBox(3, nome, email);
        textos.setMinWidth(0);
        HBox.setHgrow(textos, Priority.ALWAYS);
        HBox conteudo = new HBox(10, avatar, textos);
        conteudo.setAlignment(Pos.CENTER_LEFT);

        ToggleButton seletor = new ToggleButton();
        seletor.getStyleClass().add("acesso-perfil");
        seletor.setUserData(usuario);
        seletor.setToggleGroup(selecao);
        seletor.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        seletor.setGraphic(conteudo);
        seletor.setMinSize(0, ALTURA_PERFIL);
        seletor.setPrefHeight(ALTURA_PERFIL);
        seletor.setMaxWidth(Double.MAX_VALUE);
        conteudo.prefWidthProperty().bind(Bindings.createDoubleBinding(() -> Math.max(0,
                seletor.getWidth() - seletor.getInsets().getLeft() - seletor.getInsets().getRight()),
                seletor.widthProperty(), seletor.insetsProperty()));
        seletor.setAccessibleText(usuario.getNome() + ", " + usuario.getEmail());
        seletor.setTooltip(new Tooltip(usuario.getNome() + "\n" + usuario.getEmail()));

        Button opcoes = Icone.OPCOES.botao("Opções de " + usuario.getNome());
        opcoes.getStyleClass().add("acesso-perfil-opcoes");
        MenuItem editar = new MenuItem("Editar perfil", Icone.EDITAR.criar());
        editar.setOnAction(evento -> editarPerfil(usuario, opcoes, usuario.getNome(), usuario.getEmail(), null));
        MenuItem excluir = new MenuItem("Excluir perfil", Icone.EXCLUIR.criar());
        excluir.getStyleClass().add("acesso-excluir");
        excluir.setOnAction(evento -> confirmarExclusao(usuario, opcoes));
        ContextMenu menu = new ContextMenu(editar, excluir);
        menu.getStyleClass().add("acesso-menu");
        menu.getScene().getStylesheets().add(Tema.css());
        menu.getScene().getStylesheets().addAll(fundoAcesso.getStylesheets());
        opcoes.setOnAction(evento -> menu.show(opcoes, Side.BOTTOM, 0, 0));

        StackPane cartao = new StackPane(seletor, opcoes);
        cartao.getStyleClass().add("acesso-cartao-perfil");
        cartao.setMinWidth(0);
        cartao.pseudoClassStateChanged(ALTERNADO, indice % COLUNAS != 0);
        StackPane.setAlignment(opcoes, Pos.CENTER_RIGHT);
        StackPane.setMargin(opcoes, new Insets(0, 4, 0, 0));
        acompanharFoco(seletor, cartao);
        acompanharFoco(opcoes, cartao);
        return cartao;
    }

    private void acompanharFoco(ButtonBase botao, StackPane cartao) {
        botao.setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.ENTER) {
                evento.consume();
                botao.fire();
            }
        });
        botao.focusedProperty().addListener((obs, anterior, focado) -> {
            double alturaVisivel = rolagemPerfis.getViewportBounds().getHeight();
            double alturaRolavel = gradePerfis.getHeight() - alturaVisivel;
            if (focado && alturaRolavel > 0) {
                double topo = rolagemPerfis.getVvalue() * alturaRolavel;
                double inicio = cartao.getBoundsInParent().getMinY();
                double fim = cartao.getBoundsInParent().getMaxY();
                if (inicio < topo || fim > topo + alturaVisivel) {
                    rolagemPerfis.setVvalue((inicio < topo ? inicio : fim - alturaVisivel) / alturaRolavel);
                }
            }
        });
    }

    private void editarPerfil(Usuario usuario, Button origem, String nome, String email, String aviso) {
        if (!disponivel()) {
            return;
        }
        TextField novoNome = new TextField(nome);
        TextField novoEmail = new TextField(email);
        Label rotuloNome = new Label("Nome");
        Label rotuloEmail = new Label("E-mail");
        rotuloNome.setLabelFor(novoNome);
        rotuloEmail.setLabelFor(novoEmail);
        rotuloNome.getStyleClass().add("campo-rotulo");
        rotuloEmail.getStyleClass().add("campo-rotulo");
        VBox formulario = new VBox(12, new VBox(6, rotuloNome, novoNome), new VBox(6, rotuloEmail, novoEmail));
        if (aviso != null) {
            formulario.getChildren().add(Modal.rotulo(aviso, "texto-erro"));
        }
        double alturaFormulario = aviso == null ? 148 : 188;
        if (Modal.confirmar(janela(), "Editar perfil", null, formulario, "Salvar alterações", false, alturaFormulario)
                && disponivel()) {
            String nomeDigitado = novoNome.getText();
            String emailDigitado = novoEmail.getText();
            executar(servico -> servico.alterar(usuario.getId(), nomeDigitado, emailDigitado), atualizado -> {
                notificar(Notificacoes.Tipo.SUCESSO, "Perfil atualizado", "As alterações foram salvas.");
                carregarUsuarios(campoNome);
            }, falha -> {
                if (falha instanceof ValidacaoException || falha instanceof RegistroDuplicadoException) {
                    editarPerfil(usuario, origem, nomeDigitado, emailDigitado, mensagemDeFormulario(falha));
                } else {
                    falhaPerfil("Não foi possível editar o perfil", falha, origem);
                }
            });
        }
    }

    private void confirmarExclusao(Usuario usuario, Button origem) {
        if (!disponivel()) {
            return;
        }
        executar(servico -> servico.vinculos(usuario.getId()), vinculos -> {
            Label mensagem = Modal.rotulo(avisoExclusao(usuario, vinculos), "modal-mensagem");
            if (Modal.confirmar(janela(), "Excluir perfil", null, mensagem, "Excluir perfil", true, 174)
                    && disponivel()) {
                executar(servico -> {
                    servico.remover(usuario.getId());
                    return null;
                }, removido -> {
                    if (usuario.equals(perfilSelecionado())) {
                        selecao.selectToggle(null);
                    }
                    notificar(Notificacoes.Tipo.SUCESSO, "Perfil excluído", "O perfil foi removido da lista.");
                    carregarUsuarios(campoNome);
                }, falha -> falhaPerfil("Não foi possível excluir o perfil", falha, origem));
            }
        }, falha -> falhaPerfil("Não foi possível consultar os vínculos do perfil", falha, origem));
    }

    private static String avisoExclusao(Usuario usuario, VinculosUsuario vinculos) {
        return "O perfil de " + usuario.getNome() + " (" + usuario.getEmail() + ") será excluído.\n\n"
                + "A exclusão é permanente e também remove as carteiras vinculadas, seus saldos e transações de origem, "
                + "além dos favoritos e das movimentações fiat do perfil.\n\n"
                + "Vínculos atuais: " + vinculos.carteiras() + " carteira(s), " + vinculos.favoritos()
                + " favorito(s) e " + vinculos.movimentacoes() + " movimentação(ões) fiat.";
    }

    private <T> void executar(Function<UsuarioService, T> consulta, Consumer<T> sucesso, Consumer<Throwable> falha) {
        UsuarioService servico = aplicacao.getContexto().getUsuarioService();
        var tarefa = new Task<T>() {
            @Override
            protected T call() {
                return consulta.apply(servico);
            }
        };
        tarefaAtiva = tarefa;
        atualizarControles();
        tarefa.setOnSucceeded(evento -> {
            if (finalizar(tarefa)) {
                sucesso.accept(tarefa.getValue());
            }
        });
        tarefa.setOnFailed(evento -> {
            if (finalizar(tarefa)) {
                falha.accept(tarefa.getException());
            }
        });
        Thread thread = new Thread(tarefa, "acesso-usuarios");
        thread.setDaemon(true);
        thread.start();
    }

    private boolean finalizar(Task<?> tarefa) {
        if (aplicacao == null || tarefaAtiva != tarefa) {
            return false;
        }
        tarefaAtiva = null;
        botaoEntrar.setText("Entrar");
        botaoCriar.setText("Criar e entrar");
        atualizarControles();
        return true;
    }

    private void falhaPerfil(String titulo, Throwable falha, Node origem) {
        if (falha instanceof IntegridadeReferencialException) {
            notificar(Notificacoes.Tipo.ERRO, titulo, "Há registros associados que impedem a exclusão.");
            origem.requestFocus();
        } else if (falha instanceof RegistroNaoEncontradoException) {
            notificar(Notificacoes.Tipo.ATENCAO, titulo, "O perfil já não está no banco de dados.");
            carregarUsuarios(campoNome);
        } else {
            perfisDisponiveis = false;
            exibirEstado(titulo + ". Tente consultar o PostgreSQL novamente.", true, true);
            atualizarControles();
            botaoTentar.requestFocus();
        }
    }

    private static String mensagemDeFormulario(Throwable falha) {
        if (falha instanceof RegistroDuplicadoException) {
            return "Este e-mail já está cadastrado.";
        }
        return Dialogos.mensagemDeErro(falha);
    }

    private void exibirEstado(String mensagem, boolean falha, boolean tentarNovamente) {
        rotuloPerfis.setText(mensagem);
        rotuloPerfis.getStyleClass().setAll("label", falha ? "texto-erro" : "texto-mudo");
        mostrar(estadoPerfis, !mensagem.isEmpty());
        mostrar(botaoTentar, tentarNovamente);
        mostrar(rolagemPerfis, mensagem.isEmpty());
    }

    private void atualizarControles() {
        boolean bloqueado = !disponivel();
        rolagemPerfis.setDisable(bloqueado);
        botaoEntrar.setDisable(bloqueado || perfilSelecionado() == null);
        botaoCriar.setDisable(bloqueado);
        campoNome.setDisable(bloqueado);
        campoEmail.setDisable(bloqueado);
        botaoTentar.setDisable(tarefaAtiva != null);
    }

    private boolean disponivel() {
        return aplicacao != null && perfisDisponiveis && tarefaAtiva == null;
    }

    private Usuario perfilSelecionado() {
        var selecionado = selecao.getSelectedToggle();
        return selecionado == null ? null : (Usuario) selecionado.getUserData();
    }

    private static void mostrar(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);
    }

    private static void erro(Label rotulo, String texto) {
        rotulo.setText(texto);
        mostrar(rotulo, !texto.isEmpty());
    }

    private void atualizarEspacamento() {
        boolean compacto = fundoAcesso.getWidth() < 1120 || fundoAcesso.getHeight() < 790;
        fundoAcesso.pseudoClassStateChanged(COMPACTO, compacto);
    }

    private Window janela() {
        return fundoAcesso.getScene().getWindow();
    }

    private void notificar(Notificacoes.Tipo tipo, String titulo, String mensagem) {
        aplicacao.notificacoes().mostrar(tipo, titulo, mensagem);
    }
}
