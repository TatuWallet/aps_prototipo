package br.edu.ifpb.tatuwallet.ui;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.Effect;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.util.function.Consumer;

final class Modal {
    private Modal() {
    }

    static boolean confirmar(Window dono, String titulo, String subtitulo, Node conteudo,
                              String textoAcao, boolean destrutiva) {
        return confirmar(dono, titulo, subtitulo, conteudo, textoAcao, destrutiva, 0);
    }

    static boolean confirmar(Window dono, String titulo, String subtitulo, Node conteudo,
                              String textoAcao, boolean destrutiva, double alturaMinimaConteudo) {
        boolean[] confirmado = {false};
        exibir(dono, titulo, subtitulo, conteudo, textoAcao, destrutiva, !destrutiva, alturaMinimaConteudo,
                null, null, resposta -> {
                    confirmado[0] = true;
                    resposta.concluir();
                });
        return confirmado[0];
    }

    interface Resposta {
        void concluir();
        void falhar(String mensagem);
    }

    @FunctionalInterface
    interface Envio {
        void executar(Resposta resposta);
    }

    static void formulario(Window dono, String titulo, String subtitulo, Node conteudo,
                           String textoAcao, boolean destrutiva, Button acaoAlternativa, Envio envio) {
        exibir(dono, titulo, subtitulo, conteudo, textoAcao, destrutiva, !destrutiva, 0, acaoAlternativa, null, envio);
    }

    static void formulario(Window dono, String titulo, String subtitulo, Node conteudo,
                           String textoAcao, Button acaoAlternativa,
                           Consumer<Runnable> aoAcionarAlternativa, Envio envio) {
        exibir(dono, titulo, subtitulo, conteudo, textoAcao, false, true, 0,
                acaoAlternativa, aoAcionarAlternativa, envio);
    }

    static void confirmarTransferencia(Window dono, Node conteudo, Envio envio) {
        exibir(dono, "Confirmar transferência", null, conteudo, "Confirmar envio", false, false, 0, null, null, envio);
    }

    static void detalhes(Window dono, String titulo, Node conteudo, Button acaoAlternativa) {
        exibir(dono, titulo, null, conteudo, null, false, true, 0, acaoAlternativa, null, null);
    }

    private static void exibir(Window dono, String titulo, String subtitulo, Node conteudo,
                               String textoAcao, boolean destrutiva, boolean aceitarEnter, double alturaMinimaConteudo,
                               Button acaoAlternativa, Consumer<Runnable> aoAcionarAlternativa, Envio envio) {
        Stage janela = new Stage(StageStyle.TRANSPARENT);
        janela.initModality(dono == null ? Modality.APPLICATION_MODAL : Modality.WINDOW_MODAL);
        if (dono != null) {
            janela.initOwner(dono);
        }
        janela.setTitle(titulo == null ? "Tatu Wallet" : titulo);

        Button fechar = Icone.FECHAR.botao("Fechar");
        fechar.setId("modal-fechar");
        fechar.setOnAction(evento -> janela.close());
        VBox textos = new VBox(4);
        HBox.setHgrow(textos, Priority.ALWAYS);
        if (subtitulo != null && !subtitulo.isBlank()) {
            textos.getChildren().add(rotulo(subtitulo, "subtitulo-pagina"));
        }
        if (titulo != null && !titulo.isBlank()) {
            textos.getChildren().add(rotulo(titulo, "modal-titulo"));
        }
        HBox cabecalho = new HBox(12, textos, fechar);
        cabecalho.setAlignment(Pos.TOP_RIGHT);

        Button cancelar = new Button(textoAcao == null ? "Fechar" : "Cancelar");
        cancelar.setId("modal-cancelar");
        cancelar.getStyleClass().add("btn-secondary");
        cancelar.setCancelButton(true);
        cancelar.setOnAction(evento -> janela.close());

        var ocupado = new SimpleBooleanProperty();
        Label mensagem = rotulo("", "texto-erro");
        mensagem.setId("modal-erro");
        mensagem.managedProperty().bind(mensagem.textProperty().isNotEmpty());
        mensagem.visibleProperty().bind(mensagem.managedProperty());
        Resposta resposta = new Resposta() {
            @Override public void concluir() {
                ocupado.set(false);
                janela.close();
            }

            @Override public void falhar(String texto) {
                mensagem.setText(texto);
                ocupado.set(false);
            }
        };
        Button acao = new Button(textoAcao);
        acao.setId("modal-acao");
        acao.getStyleClass().add(destrutiva ? "btn-danger" : "btn-primary");
        acao.setDefaultButton(aceitarEnter);
        acao.setOnAction(evento -> {
            mensagem.setText("");
            ocupado.set(true);
            envio.executar(resposta);
        });
        acao.textProperty().bind(Bindings.when(ocupado)
                .then("Processando…").otherwise(textoAcao));
        acao.disableProperty().bind(ocupado);
        cancelar.disableProperty().bind(ocupado);
        fechar.disableProperty().bind(ocupado);

        HBox acoes = new HBox(10, cancelar);
        if (textoAcao != null) acoes.getChildren().add(acao);
        acoes.setAlignment(Pos.CENTER_RIGHT);
        if (acaoAlternativa != null) {
            acaoAlternativa.disableProperty().bind(ocupado);
            if (aoAcionarAlternativa != null) {
                acaoAlternativa.setOnAction(evento -> {
                    if (!ocupado.get()) aoAcionarAlternativa.accept(janela::close);
                });
            }
            acoes.getChildren().add(0, acaoAlternativa);
        }

        VBox painel = new VBox(18, cabecalho);
        painel.getStyleClass().add("modal-tatu");
        Rectangle2D area = areaVisivel(dono);
        ScrollPane corpo = new ScrollPane();
        if (conteudo != null) {
            conteudo.disableProperty().bind(ocupado);
            corpo.setContent(conteudo);
            corpo.setFitToWidth(true);
            corpo.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            corpo.setMaxHeight(Math.max(96, area.getHeight() - 200));
            corpo.setPrefViewportHeight(Math.min(480, Math.max(alturaMinimaConteudo, conteudo.prefHeight(410))));
            painel.getChildren().add(corpo);
        }
        painel.getChildren().addAll(mensagem, acoes);
        painel.setPrefWidth(Math.min(480, area.getWidth() - 32));
        Scene cena = new Scene(painel, Color.TRANSPARENT);
        cena.getStylesheets().add(Tema.css());
        Runnable ajustarTamanho = () -> {
            if (!janela.isShowing()) return;
            if (conteudo != null) {
                painel.applyCss();
                double largura = Math.max(1, painel.getPrefWidth() - painel.getInsets().getLeft()
                        - painel.getInsets().getRight() - 4);
                corpo.setPrefViewportHeight(Math.min(corpo.getMaxHeight() - 4,
                        Math.max(alturaMinimaConteudo, Math.ceil(conteudo.prefHeight(largura)) + 4)));
            }
            janela.sizeToScene();
            centralizar(janela, dono, area);
        };
        if (conteudo != null) {
            conteudo.layoutBoundsProperty().addListener((obs, antes, depois) -> {
                if (antes.getHeight() != depois.getHeight()) Platform.runLater(ajustarTamanho);
            });
        }
        mensagem.textProperty().addListener((obs, antes, depois) -> Platform.runLater(ajustarTamanho));
        cena.addEventFilter(KeyEvent.KEY_PRESSED, evento -> {
            if (evento.getCode() == KeyCode.ESCAPE) {
                evento.consume();
                if (!ocupado.get()) janela.close();
            } else if (!aceitarEnter && evento.getCode() == KeyCode.ENTER) {
                evento.consume();
                if (!ocupado.get() && (cancelar.isFocused() || fechar.isFocused())) {
                    janela.close();
                }
            }
        });
        janela.setScene(cena);
        janela.setOnCloseRequest(evento -> {
            if (ocupado.get()) evento.consume();
        });
        janela.setOnShown(evento -> {
            centralizar(janela, dono, area);
            cancelar.requestFocus();
            Platform.runLater(ajustarTamanho);
        });

        Scene cenaDona = dono == null ? null : dono.getScene();
        Parent fundo = cenaDona == null ? null : cenaDona.getRoot();
        Node foco = cenaDona == null ? null : cenaDona.getFocusOwner();
        Effect anterior = fundo == null ? null : fundo.getEffect();
        if (fundo != null) {
            GaussianBlur desfoque = new GaussianBlur(4);
            desfoque.setInput(anterior);
            ColorAdjust escurecimento = new ColorAdjust(0, 0, -0.36, 0);
            escurecimento.setInput(desfoque);
            fundo.setEffect(escurecimento);
        }
        try {
            janela.showAndWait();
        } finally {
            if (fundo != null) {
                fundo.setEffect(anterior);
            }
            if (foco != null && foco.getScene() == cenaDona && dono.isShowing()) {
                foco.requestFocus();
            }
        }
    }

    static Label rotulo(String texto, String estilo) {
        Label rotulo = new Label(texto);
        rotulo.setWrapText(true);
        rotulo.getStyleClass().add(estilo);
        return rotulo;
    }

    private static Rectangle2D areaVisivel(Window dono) {
        if (dono != null) {
            var telas = Screen.getScreensForRectangle(dono.getX() + dono.getWidth() / 2,
                    dono.getY() + dono.getHeight() / 2, 1, 1);
            if (!telas.isEmpty()) {
                return telas.get(0).getVisualBounds();
            }
        }
        return Screen.getPrimary().getVisualBounds();
    }

    private static void centralizar(Stage janela, Window dono, Rectangle2D area) {
        double centroX = dono == null ? area.getMinX() + area.getWidth() / 2 : dono.getX() + dono.getWidth() / 2;
        double centroY = dono == null ? area.getMinY() + area.getHeight() / 2 : dono.getY() + dono.getHeight() / 2;
        janela.setX(Math.max(area.getMinX(), Math.min(area.getMaxX() - janela.getWidth(), centroX - janela.getWidth() / 2)));
        janela.setY(Math.max(area.getMinY(), Math.min(area.getMaxY() - janela.getHeight(), centroY - janela.getHeight() / 2)));
    }
}
