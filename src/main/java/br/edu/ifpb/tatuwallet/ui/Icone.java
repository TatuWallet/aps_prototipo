package br.edu.ifpb.tatuwallet.ui;

import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.util.ArrayList;
import java.util.List;

enum Icone {
    INICIO("house"), CARTEIRA("wallet"), TRANSACOES("arrow-left-right"),
    MOEDAS("coins"), FIAT("credit-card"), ADICIONAR("plus"), COPIAR("copy"),
    ATUALIZAR("refresh-cw"), FAVORITAR("star"), EDITAR("pencil"), EXCLUIR("trash"),
    FECHAR("x"), VOLTAR("arrow-left"), PERFIL("user"), OPCOES("ellipsis"),
    SUCESSO("check"), INFORMACAO("info"), ATENCAO("triangle-exclamation-point"), ERRO("circle-x");

    private final String arquivo;
    private List<Element> elementos;

    Icone(String arquivo) {
        this.arquivo = arquivo;
    }

    StackPane criar() {
        Group desenho = new Group();
        // Mantém o alinhamento dos desenhos que ocupam apenas parte do viewBox.
        desenho.getChildren().add(new Rectangle(24, 24, javafx.scene.paint.Color.TRANSPARENT));
        for (Element elemento : elementos()) {
            Shape forma = switch (elemento.getTagName()) {
                case "path" -> caminho(elemento);
                case "circle" -> new Circle(numero(elemento, "cx"), numero(elemento, "cy"), numero(elemento, "r"));
                case "line" -> new Line(numero(elemento, "x1"), numero(elemento, "y1"),
                        numero(elemento, "x2"), numero(elemento, "y2"));
                case "rect" -> retangulo(elemento);
                default -> throw new IllegalStateException("Elemento SVG não suportado em " + arquivo);
            };
            forma.getStyleClass().add("icone-traco");
            desenho.getChildren().add(forma);
        }
        desenho.setScaleX(0.75);
        desenho.setScaleY(0.75);
        StackPane icone = new StackPane(desenho);
        icone.setMinSize(18, 18);
        icone.setPrefSize(18, 18);
        icone.setMaxSize(18, 18);
        icone.setMouseTransparent(true);
        return icone;
    }

    Button botao(String titulo) {
        Button botao = new Button("", criar());
        botao.getStyleClass().add("btn-icone");
        botao.setAccessibleText(titulo);
        botao.setTooltip(new Tooltip(titulo));
        return botao;
    }

    private List<Element> elementos() {
        if (elementos != null) {
            return elementos;
        }
        try (var recurso = Icone.class.getResourceAsStream("/icons/" + arquivo + ".svg")) {
            var fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Element raiz = fabrica.newDocumentBuilder().parse(recurso).getDocumentElement();
            List<Element> formas = new ArrayList<>();
            for (var no = raiz.getFirstChild(); no != null; no = no.getNextSibling()) {
                if (no instanceof Element elemento) {
                    formas.add(elemento);
                }
            }
            elementos = List.copyOf(formas);
            return elementos;
        } catch (Exception erro) {
            throw new IllegalStateException("Não foi possível carregar o ícone " + arquivo, erro);
        }
    }

    private static SVGPath caminho(Element elemento) {
        SVGPath forma = new SVGPath();
        forma.setContent(elemento.getAttribute("d"));
        return forma;
    }

    private static Rectangle retangulo(Element elemento) {
        Rectangle forma = new Rectangle(numero(elemento, "x"), numero(elemento, "y"),
                numero(elemento, "width"), numero(elemento, "height"));
        if (elemento.hasAttribute("rx")) {
            double diametro = 2 * numero(elemento, "rx");
            forma.setArcWidth(diametro);
            forma.setArcHeight(diametro);
        }
        return forma;
    }

    private static double numero(Element elemento, String atributo) {
        return Double.parseDouble(elemento.getAttribute(atributo));
    }
}
