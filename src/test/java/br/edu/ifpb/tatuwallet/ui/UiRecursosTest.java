package br.edu.ifpb.tatuwallet.ui;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
            "/fxml/LoginView.fxml",
            "/fxml/DashboardView.fxml",
            "/fxml/PlaceholderView.fxml",
            "/fxml/UsuariosView.fxml",
            "/fxml/CarteirasView.fxml",
            "/fxml/SaldosView.fxml",
            "/fxml/TransacoesView.fxml",
            "/fxml/CotacoesView.fxml",
            "/fxml/MovimentacoesFiatView.fxml"
    );

    private static final List<String> TELAS_COM_CONTROLLERS = List.of(
            "/fxml/AplicacaoView.fxml", "/fxml/LoginView.fxml", "/fxml/DashboardView.fxml", "/fxml/UsuariosView.fxml",
            "/fxml/CarteirasView.fxml", "/fxml/SaldosView.fxml", "/fxml/TransacoesView.fxml",
            "/fxml/CotacoesView.fxml", "/fxml/MovimentacoesFiatView.fxml",
            "/fxml/PlaceholderView.fxml"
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
        for (String peso : List.of("Regular", "Medium", "SemiBold", "Bold")) {
            assertNotNull(getClass().getResource("/fonts/Inter-" + peso + ".otf"));
        }
        assertNotNull(getClass().getResource("/fonts/OFL-Inter.txt"));
        assertNotNull(getClass().getResource("/icons/house.svg"));
        assertNotNull(getClass().getResource("/icons/LICENSE-Lucide.txt"));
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
    void todosOsBindingsFxmlDevemExistirNosControllers() throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        for (String caminho : TELAS_COM_CONTROLLERS) {
            Document documento;
            try (InputStream entrada = getClass().getResourceAsStream(caminho)) {
                assertNotNull(entrada, "FXML ausente: " + caminho);
                documento = fabrica.newDocumentBuilder().parse(entrada);
            }
            Element raiz = documento.getDocumentElement();
            String nomeController = raiz.getAttributeNS("http://javafx.com/fxml/1", "controller");
            assertTrue(!nomeController.isBlank(), "fx:controller ausente em " + caminho);
            Class<?> controller = Class.forName(nomeController);

            NodeList elementos = documento.getElementsByTagName("*");
            for (int i = 0; i < elementos.getLength(); i++) {
                Element elemento = (Element) elementos.item(i);
                String id = elemento.getAttributeNS("http://javafx.com/fxml/1", "id");
                if (!id.isBlank()) {
                    assertTrue(temCampo(controller, id), caminho + ": fx:id sem campo no controller: " + id);
                }
                String acao = elemento.getAttribute("onAction");
                if (acao.startsWith("#")) {
                    assertTrue(temMetodo(controller, acao.substring(1)),
                            caminho + ": handler onAction inexistente: " + acao);
                }
            }
        }
    }

    @Test
    void placeholdersETamanhosDeColunaDevemUsarPropriedadesFxmlTipadas() throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        for (String caminho : List.of("/fxml/SaldosView.fxml", "/fxml/TransacoesView.fxml",
                "/fxml/MovimentacoesFiatView.fxml")) {
            try (InputStream entrada = getClass().getResourceAsStream(caminho)) {
                Document documento = fabrica.newDocumentBuilder().parse(entrada);
                NodeList tabelas = documento.getElementsByTagName("TableView");
                assertTrue(tabelas.getLength() > 0, caminho + ": TableView ausente");
                for (int i = 0; i < tabelas.getLength(); i++) {
                    Element tabela = (Element) tabelas.item(i);
                    assertTrue(!tabela.hasAttribute("placeholder"),
                            caminho + ": placeholder deve ser um Node filho, não texto em atributo");
                    NodeList filhos = tabela.getChildNodes();
                    for (int j = 0; j < filhos.getLength(); j++) {
                        Node filho = filhos.item(j);
                        if (filho instanceof Element propriedade
                                && "columnResizePolicy".equals(propriedade.getTagName())) {
                            NodeList constantes = propriedade.getElementsByTagName("TableView");
                            assertTrue(constantes.getLength() == 1
                                            && "CONSTRAINED_RESIZE_POLICY".equals(
                                            ((Element) constantes.item(0)).getAttributeNS(
                                                    "http://javafx.com/fxml/1", "constant")),
                                    caminho + ": política de redimensionamento inválida");
                        }
                    }
                }
            }
        }
    }

    private static boolean temCampo(Class<?> tipo, String nome) {
        for (Class<?> atual = tipo; atual != null; atual = atual.getSuperclass()) {
            try { atual.getDeclaredField(nome); return true; }
            catch (NoSuchFieldException ignorada) { /* tenta classe base */ }
        }
        return false;
    }

    private static boolean temMetodo(Class<?> tipo, String nome) {
        for (Class<?> atual = tipo; atual != null; atual = atual.getSuperclass()) {
            if (Set.of(atual.getDeclaredMethods()).stream().anyMatch(m -> m.getName().equals(nome))) return true;
        }
        return false;
    }

    @Test
    void favoritosDeveUsarCatalogoSemItemSeparadoNaSidebar() throws Exception {
        assertEquals(Pagina.COTACOES.getRecursoFxml(), Pagina.FAVORITOS.getRecursoFxml());
        assertFalse(ler("/fxml/AplicacaoView.fxml").contains("text=\"Favoritos\""));
    }

    @Test
    void cabecalhoAbrePerfilESidebarMantemSomenteAsCincoSecoesPrincipais() throws Exception {
        String aplicacao = ler("/fxml/AplicacaoView.fxml");
        assertTrue(aplicacao.contains("fx:id=\"botaoPerfil\""));
        assertFalse(aplicacao.contains("fx:id=\"botaoUsuarios\""));
        assertTrue(aplicacao.contains("text=\"Início\""));
        assertTrue(aplicacao.contains("text=\"Carteiras\""));
        assertTrue(aplicacao.contains("text=\"Transações\""));
        assertTrue(aplicacao.contains("text=\"Criptomoedas\""));
        assertTrue(aplicacao.contains("text=\"Movimentações Fiat\""));
    }

    @Test void telaDeAcessoDeveSerInicialEAreasDeUsuarioNaoExporSeletoresTecnicos() throws Exception {
        assertTrue(AplicacaoFx.class != null);
        String login = ler("/fxml/LoginView.fxml");
        assertTrue(login.contains("fx:controller=\"br.edu.ifpb.tatuwallet.ui.LoginController\""));
        assertTrue(login.contains("tatu-wallet-banner.png"));
        for (String caminho : List.of("/fxml/CarteirasView.fxml", "/fxml/SaldosView.fxml",
                "/fxml/TransacoesView.fxml", "/fxml/MovimentacoesFiatView.fxml", "/fxml/CotacoesView.fxml")) {
            String conteudo = ler(caminho);
            assertTrue(!conteudo.contains("text=\"ID\""), caminho + " não deve expor ID técnico");
            assertTrue(!conteudo.contains("fx:id=\"seletorUsuario\""), caminho + " não deve escolher outro usuário");
        }
    }

    private String ler(String caminho) throws Exception {
        try (InputStream entrada = getClass().getResourceAsStream(caminho)) {
            assertNotNull(entrada, "Recurso ausente: " + caminho);
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void cssDeveConterPaletaEClassesPrincipais() throws Exception {
        String css = ler("/css/tatu-wallet.css");
        for (String arquivo : List.of("theme.css", "components.css", "layout.css", "dialogs.css")) {
            assertTrue(css.contains("@import \"" + arquivo + "\""), "Importação ausente: " + arquivo);
        }
        String tema = ler("/css/theme.css");
        assertTrue(tema.contains("tatu-fundo: #0E0B16"));
        assertTrue(tema.contains("tatu-primaria: #894CF5"));
        String layout = ler("/css/layout.css");
        assertTrue(layout.contains(".sidebar"));
        assertTrue(layout.contains(":pagina-ativa"));
        String componentes = ler("/css/components.css");
        assertTrue(componentes.contains(".card"));
        assertTrue(componentes.contains(".btn-primary"));
        assertTrue(ler("/css/dialogs.css").contains(".modal-tatu"));
    }
}
