package br.edu.ifpb.tatuwallet.ui;

import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Campos compartilhados de edição de nome e e-mail em formulários de perfil. */
final class FormularioUsuario {
    private final TextField nome;
    private final TextField email;
    private final VBox raiz;

    FormularioUsuario(String nomeAtual, String emailAtual) {
        nome = new TextField(nomeAtual == null ? "" : nomeAtual);
        email = new TextField(emailAtual == null ? "" : emailAtual);
        nome.setPromptText("Nome completo");
        email.setPromptText("exemplo@email.com");

        Label rotuloNome = rotulo("Nome", nome);
        Label rotuloEmail = rotulo("E-mail", email);
        VBox campoNome = new VBox(6, rotuloNome, nome);
        VBox campoEmail = new VBox(6, rotuloEmail, email);
        raiz = new VBox(12, campoNome, campoEmail);
    }

    private static Label rotulo(String texto, TextField campo) {
        Label rotulo = new Label(texto);
        rotulo.setLabelFor(campo);
        rotulo.getStyleClass().add("campo-rotulo");
        return rotulo;
    }

    TextField nome() { return nome; }
    TextField email() { return email; }
    VBox raiz() { return raiz; }
}
