package br.edu.ifpb.tatuwallet.ui;

import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação leve dos recursos da interface gráfica (Etapas 2 e 3).
 *
 * <p>Garante que os FXMLs, CSS e imagens existem no classpath de recursos e que os
 * documentos XML são bem formados, sem depender do toolkit JavaFX.</p>
 */
class UiRecursosTest {

    private static final List<String> FXMLS = List.of(
            "/fxml/AplicacaoView.fxml",
            "/fxml/DashboardView.fxml",
            "/fxml/PlaceholderView.fxml",
            "/fxml/UsuariosView.fxml"
    );

    @Test
    void deveExistirRecursosEssenciais() {
        for (String caminho : FXMLS) {
            assertNotNull(getClass().getResourceAsStream(caminho),
                    "Recurso FXML ausente: " + caminho);
        }
        assertNotNull(getClass().getResourceAsStream("/css/tatu-wallet.css"),
                "CSS principal ausente.");
        assertNotNull(getClass().getResourceAsStream("/images/tatu-wallet-icon.png"),
                "Ícone ausente.");
        assertNotNull(getClass().getResourceAsStream("/images/tatu-wallet-banner.png"),
                "Banner ausente.");
    }

    @Test
    void fxmlsDevemSerXmlBemFormado() throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);

        for (String caminho : FXMLS) {
            try (InputStream entrada = getClass().getResourceAsStream(caminho)) {
                assertNotNull(entrada, "Recurso FXML ausente: " + caminho);
                fabrica.newDocumentBuilder().parse(entrada);
            }
        }
    }

    @Test
    void cssDeveConterPaletaEClassesPrincipais() throws Exception {
        try (InputStream entrada = getClass().getResourceAsStream("/css/tatu-wallet.css")) {
            assertNotNull(entrada, "CSS principal ausente.");
            String css = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);

            assertTrue(css.contains("#12091F"), "Paleta: cor de fundo ausente.");
            assertTrue(css.contains("#8549E8"), "Paleta: cor primária ausente.");
            assertTrue(css.contains(".sidebar"), "Classe .sidebar ausente.");
            assertTrue(css.contains(".nav-botao-ativo"), "Classe .nav-botao-ativo ausente.");
            assertTrue(css.contains(".card"), "Classe .card ausente.");
            assertTrue(css.contains(".botao-primario"), "Classe .botao-primario ausente.");
        }
    }
}
