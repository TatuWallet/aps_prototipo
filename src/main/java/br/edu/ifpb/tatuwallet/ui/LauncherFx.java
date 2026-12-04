package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.config.ConfiguracaoAplicacao;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Ponto de entrada convencional para o launcher JavaFX não modular do jpackage. */
public final class LauncherFx {
    private LauncherFx() {
    }

    public static void main(String[] args) {
        if (ConfiguracaoAplicacao.exigeInicializadorPortatil()) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(null,
                        "Para preparar os serviços locais, abra TatuWallet.exe na raiz da distribuição.",
                        "Tatu Wallet", JOptionPane.ERROR_MESSAGE);
                System.exit(10);
            });
            return;
        }
        AplicacaoFx.main(args);
    }
}
