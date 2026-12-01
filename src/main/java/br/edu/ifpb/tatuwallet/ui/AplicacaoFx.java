package br.edu.ifpb.tatuwallet.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Ponto de entrada da interface gráfica JavaFX do Tatu Wallet.
 *
 * <p>Janela mínima da fundação JavaFX. Em etapas seguintes serão adicionados controllers,
 * telas, navegação e integração com os services existentes.</p>
 */
public class AplicacaoFx extends Application {

    @Override
    public void start(Stage palco) {
        Label titulo = new Label("Tatu Wallet — Interface Gráfica");
        Scene cena = new Scene(new StackPane(titulo), 800, 500);
        palco.setTitle("Tatu Wallet");
        palco.setScene(cena);
        palco.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
