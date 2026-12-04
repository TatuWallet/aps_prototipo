package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LoginControllerTest {
    private final AplicacaoFx aplicacao = new AplicacaoFx();
    private Stage palco;
    private Parent raiz;
    private String jdbcOriginal, schema;

    @BeforeAll
    static void iniciarToolkit() {
        try {
            Platform.startup(() -> Platform.setImplicitExit(false));
        } catch (IllegalStateException toolkitIniciado) {
            Platform.runLater(() -> Platform.setImplicitExit(false));
        }
    }

    @BeforeEach
    void prepararBancoVazio() throws Exception {
        assertTrue(Boolean.getBoolean("tatuwallet.test"));
        String jdbc = System.getProperty("DB_URL");
        assertTrue(jdbc.matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):5433/tatuwallet_test"));
        jdbcOriginal = jdbc;
        String nomeSchema = "acesso_" + UUID.randomUUID().toString().replace("-", "");
        sql("CREATE SCHEMA " + nomeSchema);
        schema = nomeSchema;
        System.setProperty("DB_URL", jdbc + "?currentSchema=" + schema);
        try (var recurso = getClass().getResourceAsStream("/sql/01_schema.sql")) {
            assertNotNull(recurso);
            sql(new String(recurso.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @AfterEach
    void fecharJanelaERestaurarBanco() throws Exception {
        try {
            if (palco != null) {
                noFx(() -> {
                    for (Window janela : List.copyOf(Window.getWindows())) {
                        if (janela instanceof Stage modal && pertenceAoPalco(modal)) {
                            modal.close();
                        }
                    }
                    aplicacao.stop();
                    palco.close();
                    return null;
                });
            }
        } finally {
            if (jdbcOriginal != null) {
                System.setProperty("DB_URL", jdbcOriginal);
            }
            if (schema != null) {
                sql("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    @Test
    void diferenciaFalhaDeEstadoVazioRecuperaECadastraPerfilPersistido() throws Exception {
        String usuarioBanco = System.getProperty("DB_USER");
        try {
            System.setProperty("DB_USER", schema);
            abrirAplicacao();
            aguardar(() -> botao("botaoTentar").isVisible());
            noFx(() -> {
                assertTrue(botao("botaoEntrar").isDisabled());
                assertTrue(botao("botaoCriar").isDisabled());
                assertFalse(raiz.lookup("#estruturaInterna").isVisible());
                assertTrue(rotulo("rotuloPerfis").getText().contains("PostgreSQL"));
                return null;
            });
        } finally {
            System.setProperty("DB_USER", usuarioBanco);
        }
        clicar("botaoTentar");
        aguardar(() -> !botao("botaoCriar").isDisabled());
        noFx(() -> {
            assertTrue(rotulo("rotuloPerfis").getText().contains("primeira conta"));
            assertTrue(botao("botaoEntrar").isDisabled());
            botao("botaoCriar").fire();
            assertTrue(rotulo("erroNome").isVisible());
            assertTrue(rotulo("erroEmail").isVisible());
            return null;
        });
        preencherCadastro("Perfil do Teste", "email-invalido");
        clicar("botaoCriar");
        aguardar(() -> rotulo("erroEmail").isVisible());
        assertEquals("Formato de e-mail inválido: email-invalido", noFx(() -> rotulo("erroEmail").getText()));

        preencherCadastro("Perfil do Teste", "PERFIL@ACESSO.TEST");
        clicar("botaoCriar");
        aguardar(() -> raiz.lookup("#estruturaInterna").isVisible());
        assertEquals("perfil@acesso.test", noFx(() -> rotulo("emailUsuario").getText()));
        assertEquals(1, new ContextoAplicacao().getUsuarioService().listar().size());
        voltarAoAcesso();
        assertTrue(noFx(() -> botao("botaoEntrar").isDisabled()));
        preencherCadastro("Perfil Duplicado", "perfil@acesso.test");
        clicar("botaoCriar");
        aguardar(() -> rotulo("erroEmail").isVisible());
        assertEquals("Este e-mail já está cadastrado.", noFx(() -> rotulo("erroEmail").getText()));
    }

    @Test
    void gerenciaPerfisPeloMenuERevalidaSelecaoAoEntrar() throws Exception {
        var servico = new ContextoAplicacao().getUsuarioService();
        Usuario primeiro = servico.inserir("Ágata dos Santos", "agata@acesso.test");
        Usuario segundo = servico.inserir("Outro Perfil", "segundo@acesso.test");
        abrirAplicacao();
        aguardar(() -> perfis().size() == 2);
        noFx(() -> {
            ToggleButton perfil = perfil(primeiro);
            assertTrue(perfil.getAccessibleText().contains(primeiro.getEmail()));
            assertEquals("ÁS", ((Label) perfil.lookup(".perfil-avatar")).getText());
            pressionarEnter(perfil);
            assertTrue(perfil.isSelected());
            assertFalse(botao("botaoEntrar").isDisabled());
            return null;
        });

        abrirMenu(primeiro, "Editar perfil");
        aguardar(() -> modal("Editar perfil") != null);
        noFx(() -> {
            Parent conteudo = modal("Editar perfil").getScene().getRoot();
            conteudo.applyCss();
            conteudo.layout();
            ScrollPane corpo = (ScrollPane) conteudo.lookup(".scroll-pane");
            assertEquals(2, corpo.getContent().lookupAll(".text-field").size());
            assertTrue(corpo.getContent().getLayoutBounds().getHeight() <= corpo.getViewportBounds().getHeight());
            return null;
        });
        clicarModal("Editar perfil", "#modal-cancelar");
        assertEquals(primeiro.getNome(), servico.buscarPorId(primeiro.getId()).getNome());
        abrirMenu(primeiro, "Editar perfil");
        aguardar(() -> modal("Editar perfil") != null);
        noFx(() -> {
            Stage modal = modal("Editar perfil");
            for (var no : modal.getScene().getRoot().lookupAll(".text-field")) {
                TextField campo = (TextField) no;
                if (campo.getText().equals(primeiro.getNome())) {
                    campo.setText("Ágata Atualizada");
                }
            }
            ((Button) modal.getScene().lookup("#modal-acao")).fire();
            return null;
        });
        aguardar(() -> perfis().stream().anyMatch(perfil -> perfil.getAccessibleText().contains("Ágata Atualizada")));
        assertTrue(noFx(() -> perfil(primeiro).isSelected()));
        assertEquals("Ágata Atualizada", servico.buscarPorId(primeiro.getId()).getNome());
        clicar("botaoEntrar");
        aguardar(() -> raiz.lookup("#estruturaInterna").isVisible());
        assertEquals("Ágata Atualizada", noFx(() -> rotulo("nomeUsuario").getText()));
        voltarAoAcesso();

        noFx(() -> {
            perfil(segundo).fire();
            return null;
        });
        abrirMenu(segundo, "Excluir perfil");
        aguardar(() -> modal("Excluir perfil") != null);
        noFx(() -> {
            Stage modal = modal("Excluir perfil");
            Button excluir = (Button) modal.getScene().lookup("#modal-acao");
            assertFalse(excluir.isDefaultButton());
            excluir.requestFocus();
            pressionarEnter(excluir);
            assertTrue(modal.isShowing());
            ((Button) modal.getScene().lookup("#modal-cancelar")).fire();
            assertTrue(perfil(segundo).isSelected());
            return null;
        });
        assertEquals(segundo, servico.buscarPorId(segundo.getId()));

        abrirMenu(segundo, "Excluir perfil");
        clicarModal("Excluir perfil", "#modal-acao");
        aguardar(() -> perfis().size() == 1 && !botao("botaoCriar").isDisabled());
        assertTrue(noFx(() -> botao("botaoEntrar").isDisabled()));
        assertThrows(RegistroNaoEncontradoException.class, () -> servico.buscarPorId(segundo.getId()));

        noFx(() -> {
            perfil(primeiro).fire();
            return null;
        });
        servico.remover(primeiro.getId());
        clicar("botaoEntrar");
        aguardar(() -> rotulo("rotuloPerfis").getText().contains("primeira conta"));
        assertTrue(noFx(() -> botao("botaoEntrar").isDisabled()));
    }

    @Test
    void perfilAtivoPodeSerEditadoNoCabecalhoSemTrocarSuaIdentidade() throws Exception {
        var servico = new ContextoAplicacao().getUsuarioService();
        Usuario original = servico.inserir("Perfil Ativo", "ativo@perfil.test");
        abrirAplicacao();
        aguardar(() -> perfis().size() == 1);
        noFx(() -> {
            perfil(original).fire();
            return null;
        });
        clicar("botaoEntrar");
        aguardar(() -> raiz.lookup("#estruturaInterna").isVisible());

        noFx(() -> {
            Button botaoPerfil = (Button) raiz.lookup("#botaoPerfil");
            Platform.runLater(botaoPerfil::fire);
            return null;
        });
        aguardar(() -> modal("Meu perfil") != null);
        noFx(() -> {
            Stage janela = modal("Meu perfil");
            assertNotNull(janela.getScene().getRoot().lookup(".perfil-resumo-modal"));
            var campos = janela.getScene().getRoot().lookupAll(".text-field").stream()
                    .map(TextField.class::cast).toList();
            assertEquals(2, campos.size());
            campos.stream().filter(campo -> campo.getText().equals(original.getNome()))
                    .findFirst().orElseThrow().setText("Perfil Atualizado");
            Button trocar = janela.getScene().getRoot().lookupAll(".button").stream()
                    .filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(botao -> "Trocar conta".equals(botao.getText())).findFirst().orElseThrow();
            trocar.requestFocus();
            Platform.runLater(trocar::fire);
            return null;
        });
        aguardar(() -> modal("Descartar alterações?") != null);
        noFx(() -> {
            Stage perfil = modal("Meu perfil");
            Stage descarte = modal("Descartar alterações?");
            assertSame(perfil, descarte.getOwner());
            assertEquals(javafx.stage.Modality.WINDOW_MODAL, descarte.getModality());
            assertNotNull(perfil.getScene().getRoot().getEffect());
            Button confirmar = (Button) descarte.getScene().lookup("#modal-acao");
            confirmar.requestFocus();
            pressionarEnter(confirmar);
            assertTrue(descarte.isShowing());
            Event.fireEvent(confirmar, new KeyEvent(KeyEvent.KEY_PRESSED, "", "",
                    KeyCode.ESCAPE, false, false, false, false));
            return null;
        });
        aguardar(() -> modal("Descartar alterações?") == null);
        noFx(() -> {
            Stage janela = modal("Meu perfil");
            assertNotNull(janela);
            assertNull(janela.getScene().getRoot().getEffect());
            assertTrue(janela.getScene().getRoot().lookupAll(".text-field").stream()
                    .map(TextField.class::cast).anyMatch(campo -> campo.getText().equals("Perfil Atualizado")));
            assertEquals("Trocar conta", ((Button) janela.getScene().getFocusOwner()).getText());
            ((Button) janela.getScene().lookup("#modal-acao")).fire();
            return null;
        });
        aguardar(() -> modal("Meu perfil") == null);
        Usuario persistido = servico.buscarPorId(original.getId());
        assertEquals(original.getId(), persistido.getId());
        assertEquals("Perfil Atualizado", persistido.getNome());
        assertEquals("ativo@perfil.test", persistido.getEmail());
        assertEquals("Perfil Atualizado", noFx(() -> rotulo("nomeUsuario").getText()));
        assertEquals("PA", noFx(() -> rotulo("avatarUsuario").getText()));
    }

    @Test
    void sondaPostgresqlEncerraAposServidorSemRespostaEPermiteNovaTentativa() throws Exception {
        Usuario usuario = new ContextoAplicacao().getUsuarioService().inserir("Perfil para sonda", "sonda@perfil.test");
        abrirAplicacao();
        aguardar(() -> perfis().size() == 1);
        noFx(() -> { perfil(usuario).fire(); return null; });
        clicar("botaoEntrar");
        aguardar(() -> rotulo("rotuloBanco").getText().endsWith("Conectado"));
        String jdbc = System.getProperty("DB_URL");
        try (var servidor = new java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            System.setProperty("DB_URL", "jdbc:postgresql://127.0.0.1:" + servidor.getLocalPort() + "/tatuwallet_test");
            clicar("botaoVerificarConexoes");
            assertTrue(noFx(() -> rotulo("rotuloBanco").getText().endsWith("Verificando")));
            aguardar(() -> rotulo("rotuloBanco").getText().endsWith("Indisponível")
                    && !botao("botaoVerificarConexoes").isDisabled(), 8);
            assertEquals("Conectada", noFx(() -> rotulo("rotuloAnvil").getText()));
        } finally {
            System.setProperty("DB_URL", jdbc);
        }
        clicar("botaoVerificarConexoes");
        aguardar(() -> rotulo("rotuloBanco").getText().endsWith("Conectado"));
    }

    @Test
    void exibeRestricaoDeIntegridadeEOfereceRolagemParaMuitosPerfis() throws Exception {
        var servico = new ContextoAplicacao().getUsuarioService();
        Usuario primeiro = servico.inserir("Perfil " + "com nome extenso ".repeat(6),
                "endereco".repeat(12) + "@acesso.test");
        for (int i = 0; i < 7; i++) {
            servico.inserir("Perfil " + i, "perfil" + i + "@acesso.test");
        }
        sql("CREATE TABLE vinculo_teste (usuario_id BIGINT REFERENCES usuario(id))");
        sql("INSERT INTO vinculo_teste VALUES (" + primeiro.getId() + ")");
        abrirAplicacao();
        aguardar(() -> perfis().size() == 8);
        noFx(() -> {
            var rolagem = (ScrollPane) raiz.lookup("#rolagemPerfis");
            assertTrue(rolagem.getContent().getBoundsInLocal().getHeight() > rolagem.getViewportBounds().getHeight());
            return null;
        });
        abrirMenu(primeiro, "Excluir perfil");
        clicarModal("Excluir perfil", "#modal-acao");
        aguardar(() -> raiz.lookupAll(".notificacao-erro").size() == 1);
        assertEquals(primeiro, servico.buscarPorId(primeiro.getId()));
        assertEquals(8, noFx(() -> perfis().size()));
    }

    private void abrirAplicacao() throws Exception {
        noFx(() -> {
            palco = new Stage();
            aplicacao.start(palco);
            raiz = palco.getScene().getRoot();
            return null;
        });
    }

    private void voltarAoAcesso() throws Exception {
        noFx(() -> {
            raiz.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(botao -> "Trocar conta".equals(botao.getText())).findFirst().orElseThrow().fire();
            return null;
        });
        aguardar(() -> !botao("botaoCriar").isDisabled());
        assertFalse(noFx(() -> raiz.lookup("#estruturaInterna").isVisible()));
    }

    private void preencherCadastro(String nome, String email) throws Exception {
        noFx(() -> {
            ((TextField) raiz.lookup("#campoNome")).setText(nome);
            ((TextField) raiz.lookup("#campoEmail")).setText(email);
            return null;
        });
    }

    private void abrirMenu(Usuario perfil, String acao) throws Exception {
        noFx(() -> {
            Button opcoes = (Button) perfil(perfil).getParent().lookup(".acesso-perfil-opcoes");
            pressionarEnter(opcoes);
            ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance)
                    .map(ContextMenu.class::cast).filter(item -> item.getOwnerNode() == opcoes).findFirst().orElseThrow();
            var item = menu.getItems().stream().filter(opcao -> opcao.getText().equals(acao)).findFirst().orElseThrow();
            menu.hide();
            Platform.runLater(item::fire);
            return null;
        });
    }

    private void clicarModal(String titulo, String id) throws Exception {
        aguardar(() -> modal(titulo) != null);
        noFx(() -> {
            ((Button) modal(titulo).getScene().lookup(id)).fire();
            return null;
        });
    }

    private Stage modal(String titulo) {
        return Window.getWindows().stream().filter(Stage.class::isInstance).map(Stage.class::cast)
                .filter(janela -> pertenceAoPalco(janela) && titulo.equals(janela.getTitle()))
                .findFirst().orElse(null);
    }

    private boolean pertenceAoPalco(Stage janela) {
        for (Window dono = janela.getOwner(); dono instanceof Stage pai; dono = pai.getOwner()) {
            if (pai == palco) return true;
        }
        return false;
    }

    private List<ToggleButton> perfis() {
        raiz.applyCss();
        raiz.layout();
        return raiz.lookupAll(".acesso-perfil").stream().map(ToggleButton.class::cast).toList();
    }

    private ToggleButton perfil(Usuario usuario) {
        return perfis().stream().filter(botao -> usuario.equals(botao.getUserData())).findFirst().orElseThrow();
    }

    private void clicar(String id) throws Exception {
        noFx(() -> {
            botao(id).fire();
            return null;
        });
    }

    private Button botao(String id) {
        return (Button) raiz.lookup("#" + id);
    }

    private Label rotulo(String id) {
        return (Label) raiz.lookup("#" + id);
    }

    private static void pressionarEnter(ButtonBase no) {
        Event.fireEvent(no, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
    }

    private static void sql(String consulta) throws Exception {
        try (var conexao = ConnectionFactory.getConnection(); var comando = conexao.createStatement()) {
            comando.execute(consulta);
        }
    }

    private static void aguardar(Callable<Boolean> condicao) throws Exception {
        aguardar(condicao, 5);
    }

    private static void aguardar(Callable<Boolean> condicao, int segundos) throws Exception {
        long ate = System.nanoTime() + TimeUnit.SECONDS.toNanos(segundos);
        while (!noFx(condicao)) {
            assertTrue(System.nanoTime() < ate, "O estado esperado da interface não foi atingido");
            Thread.sleep(25);
        }
    }

    private static <T> T noFx(Callable<T> acao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(acao);
        Platform.runLater(tarefa);
        return tarefa.get(10, TimeUnit.SECONDS);
    }
}
