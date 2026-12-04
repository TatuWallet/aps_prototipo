package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class CarteirasFluxoTest {
    private static final String NOVA = "Nova carteira";
    private static final String EDITAR = "Editar carteira";
    private static final String EXCLUIR = "Excluir carteira";
    private static final String REGISTRAR = "Registrar snapshot";
    private Stage janela;
    private Parent raiz;
    private AplicacaoController app;

    @Test
    void integraCarteirasESnapshotsNaInterface() throws Exception {
        assertTrue(Boolean.getBoolean("tatuwallet.test"));
        assertEquals("http://127.0.0.1:8546", System.getProperty("ANVIL_URL"));
        try (var conn = ConnectionFactory.getConnection(); var stmt = conn.createStatement();
             var rs = stmt.executeQuery("SELECT current_database()")) {
            assertTrue(rs.next());
            assertEquals("tatuwallet_test", rs.getString(1));
        }
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignorada) {
            // Toolkit já iniciado pela suíte.
        }

        ContextoAplicacao contexto = new ContextoAplicacao();
        String chave = UUID.randomUUID().toString().replace("-", "");
        String endereco = "0x" + chave + "aabbccdd";
        Usuario perfil = contexto.getUsuarioService().inserir("Perfil de teste", chave + "@example.invalid");
        Usuario vazio = contexto.getUsuarioService().inserir("Perfil sem carteiras", "vazio-" + chave + "@example.invalid");
        try {
            fx(() -> {
                Platform.setImplicitExit(false);
                Tema.carregarFontes();
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/AplicacaoView.fxml"));
                raiz = loader.load();
                app = loader.getController();
                app.setContexto(contexto);
                janela = new Stage(StageStyle.UNDECORATED);
                janela.setScene(new Scene(raiz, 1366, 768));
                janela.show();
                app.entrarComo(perfil);
                return null;
            });

            abrir(() -> botaoId("novaCarteira").fire(), NOVA);
            assertTrue(fx(() -> modal(NOVA).getScene().lookup("#endereco-carteira") == null));
            captura("modal-criar", NOVA, 1366, 768);
            cancelar(NOVA);
            aguardar("perfil vazio", () -> texto("estadoLista").startsWith("Nenhuma"));
            captura("sem-carteiras", null, 1366, 768);

            abrir(() -> botaoId("nova-carteira").fire(), NOVA);
            preencher(NOVA, "apelido-carteira", "Carteira principal QA");
            acao(NOVA);
            aguardar("seleção da carteira criada", () -> texto("apelido").equals("Carteira principal QA"));
            Carteira criada = contexto.getCarteiraService().listarPorUsuario(perfil.getId()).get(0);
            assertEquals(TipoCarteira.CRIADA, criada.getTipo());

            abrir(() -> botaoId("nova-carteira").fire(), NOVA);
            fx(() -> { ((ToggleButton) modal(NOVA).getScene().lookup("#modo-importar")).fire(); return null; });
            aguardar("campo Ethereum", () -> modal(NOVA).getScene().lookup("#endereco-carteira") instanceof TextField);
            captura("modal-importar", NOVA, 1366, 768);
            preencher(NOVA, "endereco-carteira", "inválido");
            acao(NOVA);
            aguardar("validação do endereço", () -> erroModal(NOVA).contains("42 caracteres"));
            preencher(NOVA, "endereco-carteira", "0x" + criada.getEndereco().substring(2).toUpperCase(Locale.ROOT));
            acao(NOVA);
            aguardar("duplicidade global", () -> erroModal(NOVA).contains("cadastrado"));
            preencher(NOVA, "apelido-carteira", "Reserva QA");
            preencher(NOVA, "endereco-carteira", endereco);
            acao(NOVA);
            aguardar("seleção da carteira importada", () -> texto("apelido").equals("Reserva QA"));
            Carteira importada = contexto.getCarteiraService().listarPorUsuario(perfil.getId()).get(1);

            fx(() -> {
                botaoId("consultar").fire();
                botao("Carteira principal QA").fire();
                botaoId("consultar").fire();
                return null;
            });
            aguardar("saldo da criada após troca rápida", () -> texto("detalheOnChain").contains("bem-sucedida"));
            assertNotEquals("0,0000 ETH", fx(() -> texto("valorOnChain")));
            captura("criada-selecionada", null, 1366, 768);
            fx(() -> { botao("Reserva QA").fire(); return null; });
            aguardar("saldo zero da importada", () -> texto("valorOnChain").equals("0,0000 ETH")
                    && texto("detalheOnChain").contains("bem-sucedida"));
            assertTrue(contexto.getSaldoService().listar(importada.getId(), null, null, null).isEmpty());
            captura("importada-selecionada", null, 1366, 768);

            fx(() -> {
                botaoId("copiarEndereco").fire();
                assertEquals(endereco, Clipboard.getSystemClipboard().getString());
                return null;
            });
            abrir(() -> botaoId("registrar").fire(), REGISTRAR);
            captura("modal-registrar-snapshot", REGISTRAR, 1366, 768);
            acao(REGISTRAR);
            aguardar("snapshot gravado", () -> raiz.lookupAll(".snapshot-item").size() == 1);
            abrir(() -> botao("Editar").fire(), "Editar snapshot");
            preencher("Editar snapshot", "valor-snapshot", "0,123456789012345678");
            acao("Editar snapshot");
            aguardar("snapshot atualizado", () -> modal("Editar snapshot") == null
                    && raiz.lookupAll(".snapshot-item").stream().flatMap(n -> n.lookupAll(".label").stream())
                    .anyMatch(n -> n instanceof Label l && l.getText().startsWith("0,123456789012345678")));
            assertEquals("0,0000 ETH", fx(() -> texto("valorOnChain")));
            assertEquals(0, new BigDecimal("0.123456789012345678").compareTo(contexto.getSaldoService()
                    .listar(importada.getId(), null, null, null).get(0).getValorEth()));
            captura("historico-snapshots", null, 1366, 768);
            captura("carteiras-1920x1080", null, 1920, 1080);
            captura("carteiras-1366x768", null, 1366, 768);
            captura("carteiras-1000x650", null, 1000, 650);

            abrir(() -> botao("Remover").fire(), "Remover snapshot");
            acao("Remover snapshot");
            aguardar("snapshot removido", () -> texto("estadoHistorico").startsWith("Nenhum"));
            assertTrue(contexto.getSaldoService().listar(importada.getId(), null, null, null).isEmpty());

            abrir(() -> opcoes("Reserva QA").fire(), EDITAR);
            captura("modal-editar", EDITAR, 1366, 768);
            preencher(EDITAR, "apelido-carteira", "Reserva atualizada");
            acao(EDITAR);
            aguardar("apelido atualizado", () -> texto("apelido").equals("Reserva atualizada"));
            assertEquals(endereco, contexto.getCarteiraService().buscarPorId(importada.getId()).getEndereco());

            abrir(() -> botaoId("registrar").fire(), REGISTRAR);
            acao(REGISTRAR);
            aguardar("snapshot da carteira a excluir", () -> raiz.lookupAll(".snapshot-item").size() == 1);
            abrir(() -> opcoes("Reserva atualizada").fire(), EDITAR);
            abrir(() -> botao(modal(EDITAR).getScene().getRoot(), EXCLUIR).fire(), EXCLUIR);
            aguardar("contagem de vínculos", () -> rotulos(modal(EXCLUIR)).contains("1 snapshot(s)"));
            captura("confirmar-exclusao", EXCLUIR, 1366, 768);
            fx(() -> {
                Button excluir = (Button) modal(EXCLUIR).getScene().lookup("#modal-acao");
                excluir.requestFocus();
                excluir.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                        false, false, false, false));
                assertNotNull(modal(EXCLUIR));
                return null;
            });
            cancelar(EXCLUIR);
            assertEquals(1, contexto.getSaldoService().listar(importada.getId(), null, null, null).size());
            abrir(() -> botao(modal(EDITAR).getScene().getRoot(), EXCLUIR).fire(), EXCLUIR);
            aguardar("vínculos após cancelamento", () -> rotulos(modal(EXCLUIR)).contains("1 snapshot(s)"));
            acao(EXCLUIR);
            aguardar("seleção restaurada", () -> texto("apelido").equals("Carteira principal QA"));
            assertEquals(1, contexto.getCarteiraService().listarPorUsuario(perfil.getId()).size());
            assertTrue(contexto.getSaldoService().listar(importada.getId(), null, null, null).isEmpty());

            fx(() -> { app.navegar(Pagina.DASHBOARD); return null; });
            aguardar("saldo atualizado no Dashboard", () -> "Consolidado".equals(texto("situacaoSaldo")));
            fx(() -> {
                assertNull(raiz.lookup("#botaoSaldos"));
                assertNull(raiz.lookup("#botaoFavoritos"));
                assertNotNull(botaoId("botaoCotacoes"));
                app.navegar(Pagina.SALDOS);
                return null;
            });
            aguardar("redirecionamento da rota de Saldos", () -> "Carteira principal QA".equals(texto("apelido")));
            fx(() -> { botao("Trocar conta").fire(); app.entrarComo(vazio); botaoId("botaoCarteiras").fire(); return null; });
            aguardar("isolamento entre perfis", () -> texto("estadoLista").startsWith("Nenhuma")
                    && raiz.lookupAll(".carteira-item").isEmpty());

            String url = System.getProperty("ANVIL_URL");
            ContextoAplicacao offline;
            try {
                System.setProperty("ANVIL_URL", "http://127.0.0.1:1");
                offline = new ContextoAplicacao();
            } finally {
                System.setProperty("ANVIL_URL", url);
            }
            fx(() -> {
                botao("Trocar conta").fire();
                app.setContexto(offline);
                app.entrarComo(perfil);
                botaoId("botaoCarteiras").fire();
                return null;
            });
            aguardar("carteiras com Anvil indisponível", () -> texto("apelido").equals("Carteira principal QA"));
            fx(() -> { botaoId("consultar").fire(); return null; });
            aguardar("falha sem zero", () -> texto("detalheOnChain").startsWith("Anvil indisponível.")
                    && texto("valorOnChain").equals("— ETH"));
            captura("anvil-indisponivel", null, 1366, 768);
            abrir(() -> botaoId("nova-carteira").fire(), NOVA);
            acao(NOVA);
            aguardar("criação exige Anvil", () -> erroModal(NOVA).contains("Anvil"));
            fx(() -> { ((ToggleButton) modal(NOVA).getScene().lookup("#modo-importar")).fire(); return null; });
            preencher(NOVA, "apelido-carteira", "Reserva offline QA");
            preencher(NOVA, "endereco-carteira", endereco);
            acao(NOVA);
            aguardar("importação sem acesso ao Anvil", () -> texto("apelido").equals("Reserva offline QA"));
        } finally {
            fx(() -> {
                for (Window aberta : java.util.List.copyOf(Window.getWindows())) {
                    if (aberta instanceof Stage stage && pertenceAJanela(stage)) aberta.hide();
                }
                if (app != null) app.encerrar();
                return null;
            });
            contexto.getUsuarioService().remover(perfil.getId());
            contexto.getUsuarioService().remover(vazio.getId());
        }
    }

    private boolean pertenceAJanela(Stage stage) {
        Window atual = stage;
        while (atual instanceof Stage candidata) {
            if (candidata == janela) return true;
            atual = candidata.getOwner();
        }
        return false;
    }

    private void abrir(Runnable acao, String titulo) throws Exception {
        Platform.runLater(acao);
        aguardar(titulo, () -> modal(titulo) != null);
    }

    private void preencher(String titulo, String id, String texto) throws Exception {
        fx(() -> {
            ((TextField) modal(titulo).getScene().lookup("#" + id)).setText(texto);
            return null;
        });
    }

    private void acao(String titulo) throws Exception {
        fx(() -> { ((Button) modal(titulo).getScene().lookup("#modal-acao")).fire(); return null; });
    }

    private void cancelar(String titulo) throws Exception {
        fx(() -> { ((Button) modal(titulo).getScene().lookup("#modal-cancelar")).fire(); return null; });
    }

    private Stage modal(String titulo) {
        return Window.getWindows().stream().filter(w -> w instanceof Stage s && titulo.equals(s.getTitle()))
                .map(Stage.class::cast).findFirst().orElse(null);
    }

    private Button botaoId(String id) { return (Button) raiz.lookup("#" + id); }
    private Button botao(String texto) { return botao(raiz, texto); }
    private static Button botao(Parent pai, String texto) {
        return pai.lookupAll(".button").stream().filter(n -> n instanceof Button b && texto.equals(b.getText()))
                .map(Button.class::cast).findFirst().orElseThrow();
    }

    private Button opcoes(String nome) {
        return raiz.lookupAll(".carteira-opcoes").stream()
                .filter(n -> ("Gerenciar " + nome).equals(n.getAccessibleText()))
                .map(Button.class::cast).findFirst().orElseThrow();
    }

    private String texto(String id) {
        return raiz.lookup("#" + id) instanceof Label l && l.getText() != null ? l.getText() : "";
    }

    private String erroModal(String titulo) {
        return modal(titulo) == null ? "" : ((Label) modal(titulo).getScene().lookup("#modal-erro")).getText();
    }

    private static String rotulos(Stage modal) {
        return modal.getScene().getRoot().lookupAll(".label").stream().map(Label.class::cast)
                .map(Label::getText).reduce("", (a, b) -> a + "\n" + b);
    }

    private void captura(String nome, String titulo, int largura, int altura) throws Exception {
        fx(() -> { janela.setWidth(largura); janela.setHeight(altura); return null; });
        aguardar("resolução " + nome, () -> janela.getScene().getWidth() == largura
                && janela.getScene().getHeight() == altura);
        String destino = System.getProperty("n43.capturas");
        BufferedImage imagem = fx(() -> {
            raiz.applyCss();
            raiz.layout();
            if (destino != null) {
                raiz.lookupAll(".notificacao .button").stream().map(Button.class::cast).forEach(Button::fire);
                raiz.layout();
            }
            GridPane grade = (GridPane) raiz.lookup("#colunas");
            assertEquals(largura == 1000 ? 1 : 2, grade.getColumnConstraints().size());
            if (largura == 1000) {
                ScrollPane pagina = (ScrollPane) raiz.lookup("#pagina");
                assertTrue(pagina.getContent().getBoundsInLocal().getHeight() > pagina.getViewportBounds().getHeight());
            }
            if (destino == null) return null;
            BufferedImage fundo = converter(janela.getScene().snapshot(null));
            if (titulo != null) {
                BufferedImage painel = converter(modal(titulo).getScene().snapshot(null));
                var pincel = fundo.createGraphics();
                pincel.drawImage(painel, (largura - painel.getWidth()) / 2,
                        (altura - painel.getHeight()) / 2, null);
                pincel.dispose();
            }
            return fundo;
        });
        if (imagem != null) {
            Path pasta = Files.createDirectories(Path.of(destino));
            ImageIO.write(imagem, "png", pasta.resolve(nome + ".png").toFile());
        }
    }

    private static BufferedImage converter(WritableImage imagem) {
        int largura = (int) imagem.getWidth();
        int altura = (int) imagem.getHeight();
        int[] pixels = new int[largura * altura];
        imagem.getPixelReader().getPixels(0, 0, largura, altura,
                PixelFormat.getIntArgbInstance(), pixels, 0, largura);
        BufferedImage png = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_ARGB);
        png.setRGB(0, 0, largura, altura, pixels, 0, largura);
        return png;
    }

    private static void aguardar(String etapa, BooleanSupplier condicao) throws Exception {
        for (int i = 0; i < 100; i++) {
            if (fx(condicao::getAsBoolean)) return;
            Thread.sleep(50);
        }
        fail("Tempo esgotado em " + etapa);
    }

    private static <T> T fx(Callable<T> acao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(acao);
        Platform.runLater(tarefa);
        return tarefa.get(10, TimeUnit.SECONDS);
    }
}
