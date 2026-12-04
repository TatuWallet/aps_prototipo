package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class CarteirasControllerTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final Gson gson = new Gson();
    private final List<Long> usuariosCriados = new ArrayList<>();
    private final List<HttpServer> servidores = new ArrayList<>();
    private String anvilUrlOriginal;

    @BeforeAll
    static void iniciarJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Toolkit já iniciado por outro teste
        }
    }

    @BeforeEach
    void guardarAnvilUrl() {
        anvilUrlOriginal = System.getProperty("ANVIL_URL");
    }

    @AfterEach
    void limpar() {
        if (anvilUrlOriginal == null) {
            System.clearProperty("ANVIL_URL");
        } else {
            System.setProperty("ANVIL_URL", anvilUrlOriginal);
        }
        for (HttpServer servidor : servidores) {
            servidor.stop(0);
        }
        servidores.clear();
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private <T> T noFx(Supplier<T> acao) throws Exception {
        CompletableFuture<T> futuro = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                futuro.complete(acao.get());
            } catch (Throwable t) {
                futuro.completeExceptionally(t);
            }
        });
        return futuro.get(10, TimeUnit.SECONDS);
    }

    private String novoEndereco() {
        String hex = (UUID.randomUUID().toString() + UUID.randomUUID().toString())
                .replace("-", "")
                .substring(0, 40);
        return "0x" + hex.toLowerCase(Locale.ROOT);
    }

    private Usuario criarUsuario(ContextoAplicacao contexto, String prefixo) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = contexto.getUsuarioService().inserir("FX " + prefixo, prefixo + "-" + s + "@tatu.edu.br");
        usuariosCriados.add(u.getId());
        return u;
    }

    private void iniciarAnvilSimulado(List<String> contas, long atrasoMs) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] bytes = gson.toJson(Map.of("jsonrpc", "2.0", "id", 1, "result", contas))
                .getBytes(StandardCharsets.UTF_8);
        server.createContext("/", exchange -> {
            if (atrasoMs > 0) {
                try {
                    Thread.sleep(atrasoMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        servidores.add(server);
        System.setProperty("ANVIL_URL", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private CarteirasController carregarController(ContextoAplicacao contexto) throws Exception {
        return noFx(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/CarteirasView.fxml"));
                loader.load();
                CarteirasController controller = loader.getController();
                controller.setAplicacao(new AplicacaoController() {
                    @Override
                    public ContextoAplicacao getContexto() {
                        return contexto;
                    }
                });
                return controller;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test
    void dialogoDeveAlternarEntreCriadaEImportadaOcultandoOuExigindoEndereco() throws Exception {
        Usuario u = new Usuario(1L, "Ana", "ana@tatu.edu.br");
        noFx(() -> {
            CarteiraDialog dialog = new CarteiraDialog(null, null, List.of(u), u);
            assertEquals(TipoCarteira.CRIADA, dialog.getTipoCombo().getValue());
            assertFalse(dialog.getEnderecoField().isVisible());
            assertFalse(dialog.getEnderecoField().isManaged());
            assertTrue(dialog.getExplicacaoAnvilLabel().isVisible());

            dialog.getTipoCombo().setValue(TipoCarteira.IMPORTADA);
            assertTrue(dialog.getEnderecoField().isVisible());
            assertTrue(dialog.getEnderecoField().isManaged());
            assertFalse(dialog.getExplicacaoAnvilLabel().isVisible());

            dialog.getTipoCombo().setValue(TipoCarteira.CRIADA);
            assertFalse(dialog.getEnderecoField().isVisible());
            assertTrue(dialog.getExplicacaoAnvilLabel().isVisible());
            return null;
        });
    }

    @Test
    void dialogoDeEdicaoDeveManterTipoDesabilitado() throws Exception {
        Usuario usuario = new Usuario(1L, "Ana", "ana@tatu.edu.br");
        Carteira criada = new Carteira(1L, novoEndereco(), TipoCarteira.CRIADA, "Principal", usuario);
        Carteira importada = new Carteira(2L, novoEndereco(), TipoCarteira.IMPORTADA, "Externa", usuario);
        noFx(() -> {
            CarteiraDialog dialogCriada = new CarteiraDialog(null, criada, List.of(usuario));
            assertTrue(dialogCriada.getTipoCombo().isDisabled());
            assertEquals(TipoCarteira.CRIADA, dialogCriada.getTipoCombo().getValue());

            CarteiraDialog dialogImportada = new CarteiraDialog(null, importada, List.of(usuario));
            assertTrue(dialogImportada.getTipoCombo().isDisabled());
            assertEquals(TipoCarteira.IMPORTADA, dialogImportada.getTipoCombo().getValue());
            return null;
        });
    }

    @Test
    void editarCarteiraImportadaPreservaTipoEEnderecoEAlteraApelido() throws Exception {
        ContextoAplicacao contexto = new ContextoAplicacao();
        Usuario usuario = criarUsuario(contexto, "editar-importada");
        Carteira importada = contexto.getCarteiraService()
                .importarCarteira(usuario.getId(), novoEndereco(), "Antes");

        Carteira atualizada = contexto.getCarteiraService().alterar(importada.getId(), "Depois");

        assertEquals(TipoCarteira.IMPORTADA, atualizada.getTipo());
        assertEquals(importada.getEndereco(), atualizada.getEndereco());
        assertEquals("Depois", atualizada.getApelido());
        Carteira persistida = contexto.getCarteiraService().buscarPorId(importada.getId());
        assertEquals(TipoCarteira.IMPORTADA, persistida.getTipo());
        assertEquals(importada.getEndereco(), persistida.getEndereco());
    }

    @Test
    void deveCadastrarCarteiraCriadaViaAnvilEAtualizarTabela() throws Exception {
        String conta0 = novoEndereco();
        iniciarAnvilSimulado(List.of(conta0), 0);
        ContextoAplicacao contexto = new ContextoAplicacao();
        Usuario usuario = criarUsuario(contexto, "criada");
        contexto.entrar(usuario);
        CarteirasController controller = carregarController(contexto);

        CompletableFuture<Carteira> criadaFuturo = new CompletableFuture<>();
        noFx(() -> {
            controller.salvar(null, new CarteiraDialog.Dados(usuario, null, TipoCarteira.CRIADA, "Principal"),
                    criadaFuturo::complete, criadaFuturo::completeExceptionally);
            return null;
        });

        Carteira criada = criadaFuturo.get(10, TimeUnit.SECONDS);
        assertEquals(conta0, criada.getEndereco());
        assertEquals(TipoCarteira.CRIADA, criada.getTipo());

        Thread.sleep(250);
        noFx(() -> {
            try {
                var campo = controller.getClass().getDeclaredField("tabelaCarteiras");
                campo.setAccessible(true);
                @SuppressWarnings("unchecked")
                TableView<Carteira> tabela = (TableView<Carteira>) campo.get(controller);
                assertTrue(tabela.getItems().stream().anyMatch(c -> conta0.equals(c.getEndereco())));
                return null;
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test
    void deveImportarCarteiraManualMesmoComAnvilIndisponivel() throws Exception {
        System.setProperty("ANVIL_URL", "http://127.0.0.1:1");
        ContextoAplicacao contexto = new ContextoAplicacao();
        Usuario usuario = criarUsuario(contexto, "importada");
        contexto.entrar(usuario);
        CarteirasController controller = carregarController(contexto);
        String endereco = novoEndereco();

        CompletableFuture<Carteira> futuro = new CompletableFuture<>();
        noFx(() -> {
            controller.salvar(null, new CarteiraDialog.Dados(usuario, endereco, TipoCarteira.IMPORTADA, "Externa"),
                    futuro::complete, futuro::completeExceptionally);
            return null;
        });

        Carteira importada = futuro.get(10, TimeUnit.SECONDS);
        assertEquals(endereco, importada.getEndereco());
        assertEquals(TipoCarteira.IMPORTADA, importada.getTipo());
    }

    @Test
    void deveTratarAnvilIndisponivelEPoolEsgotada() throws Exception {
        System.setProperty("ANVIL_URL", "http://127.0.0.1:1");
        ContextoAplicacao offlineCtx = new ContextoAplicacao();
        Usuario uOffline = criarUsuario(offlineCtx, "offline");
        offlineCtx.entrar(uOffline);
        CarteirasController ctrlOffline = carregarController(offlineCtx);

        CompletableFuture<Throwable> erroOffline = new CompletableFuture<>();
        noFx(() -> {
            ctrlOffline.salvar(null, new CarteiraDialog.Dados(uOffline, null, TipoCarteira.CRIADA, "Off"),
                    c -> erroOffline.complete(null), erroOffline::complete);
            return null;
        });
        assertInstanceOf(AnvilIndisponivelException.class, erroOffline.get(10, TimeUnit.SECONDS));

        String conta0 = novoEndereco();
        iniciarAnvilSimulado(List.of(conta0), 0);
        ContextoAplicacao poolCtx = new ContextoAplicacao();
        Usuario uPool = criarUsuario(poolCtx, "pool");
        poolCtx.entrar(uPool);
        poolCtx.getCarteiraService().importarCarteira(uPool.getId(), conta0, "Ocupada");
        CarteirasController ctrlPool = carregarController(poolCtx);

        CompletableFuture<Throwable> erroPool = new CompletableFuture<>();
        noFx(() -> {
            ctrlPool.salvar(null, new CarteiraDialog.Dados(uPool, null, TipoCarteira.CRIADA, "SemConta"),
                    c -> erroPool.complete(null), erroPool::complete);
            return null;
        });
        Throwable exPool = erroPool.get(10, TimeUnit.SECONDS);
        assertInstanceOf(ValidacaoException.class, exPool);
        assertTrue(exPool.getMessage().contains("--accounts"));
    }

    @Test
    void deveImpedirSubmissoesDuplicadasDuranteProcessamento() throws Exception {
        String conta0 = novoEndereco();
        iniciarAnvilSimulado(List.of(conta0), 400);
        ContextoAplicacao contexto = new ContextoAplicacao();
        Usuario usuario = criarUsuario(contexto, "duplicada");
        contexto.entrar(usuario);
        CarteirasController controller = carregarController(contexto);

        CountDownLatch concluida = new CountDownLatch(1);
        AtomicInteger execucoes = new AtomicInteger(0);
        noFx(() -> {
            CarteiraDialog.Dados dados = new CarteiraDialog.Dados(usuario, null, TipoCarteira.CRIADA, "Unica");
            controller.salvar(null, dados, c -> {
                execucoes.incrementAndGet();
                concluida.countDown();
            }, err -> concluida.countDown());
            assertTrue(controller.isSalvando());
            // Segunda submissão simultânea deve ser ignorada
            controller.salvar(null, dados, c -> execucoes.incrementAndGet(), err -> {});
            return null;
        });

        assertTrue(concluida.await(10, TimeUnit.SECONDS));
        assertEquals(1, execucoes.get());
        assertEquals(1, contexto.getCarteiraService().listarPorUsuario(usuario.getId()).size());
    }
}
