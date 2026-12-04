package br.edu.ifpb.tatuwallet.ui;

import javafx.scene.text.Font;

import java.net.URL;
import java.util.List;
import java.util.logging.Logger;

final class Tema {
    private static final Logger LOG = Logger.getLogger(Tema.class.getName());

    private Tema() {
    }

    static String css() {
        return Tema.class.getResource("/css/tatu-wallet.css").toExternalForm();
    }

    static void carregarFontes() {
        for (String peso : List.of("Regular", "Medium", "SemiBold", "Bold")) {
            URL recurso = Tema.class.getResource("/fonts/Inter-" + peso + ".otf");
            if (recurso == null || Font.loadFont(recurso.toExternalForm(), 14) == null) {
                LOG.warning("Fonte Inter " + peso + " indisponível. O JavaFX usará uma fonte de fallback.");
            }
        }
    }
}
