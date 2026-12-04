package br.edu.ifpb.tatuwallet.ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Ponto de entrada da interface gráfica JavaFX do Tatu Wallet.
 *
 * <p>Carrega o layout raiz (AplicacaoView.fxml), que contém a sidebar fixa, o cabeçalho
 * com o título da página, a área central de conteúdo e a barra de status das conexões.</p>
 */
public class AplicacaoFx extends Application {

    private static final double LARGURA_INICIAL = 1280;
    private static final double ALTURA_INICIAL = 820;
    private static final double LARGURA_MINIMA = 1000;
    private static final double ALTURA_MINIMA = 650;

    @Override
    public void start(Stage palco) throws IOException {
        Parent raiz = new FXMLLoader(getClass().getResource("/fxml/AplicacaoView.fxml")).load();
        Scene cena = new Scene(raiz, LARGURA_INICIAL, ALTURA_INICIAL);

        palco.setTitle("Tatu Wallet");
        palco.setScene(cena);
        palco.setMinWidth(LARGURA_MINIMA);
        palco.setMinHeight(ALTURA_MINIMA);
        palco.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
