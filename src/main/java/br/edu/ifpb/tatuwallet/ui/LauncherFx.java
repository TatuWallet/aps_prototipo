package br.edu.ifpb.tatuwallet.ui;

/** Ponto de entrada convencional para o launcher JavaFX não modular do jpackage. */
public final class LauncherFx {
    private LauncherFx() {
    }

    public static void main(String[] args) {
        AplicacaoFx.main(args);
    }
}
