package br.edu.ifpb.tatuwallet.ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;

/** Ponto de entrada da interface gráfica JavaFX do Tatu Wallet. */
public class AplicacaoFx extends Application {
    private AplicacaoController controller;

    @Override
    public void start(Stage palco) throws IOException {
        Tema.carregarFontes();
        FXMLLoader carregador = new FXMLLoader(getClass().getResource("/fxml/AplicacaoView.fxml"));
        Parent raiz = carregador.load();
        controller = carregador.getController();
        var area = Screen.getPrimary().getVisualBounds();
        Scene cena = new Scene(raiz, Math.min(1280, area.getWidth() - 32), Math.min(820, area.getHeight() - 52));

        palco.setTitle("Tatu Wallet");
        palco.getIcons().add(new Image(getClass().getResource("/images/tatu-wallet-icon.png").toExternalForm()));
        palco.setScene(cena);
        palco.setMinWidth(Math.min(1000, area.getWidth()));
        palco.setMinHeight(Math.min(650, area.getHeight()));
        palco.show();
    }

    @Override
    public void stop() {
        if (controller != null) {
            controller.encerrar();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
