package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.BlockchainException;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.RpcException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.net.URL;
import java.util.Optional;

/**
 * Utilitário da interface gráfica: Alert modais com o tema do aplicativo e tradução das
 * exceções do backend para mensagens em português.
 *
 * <p>Não contém regras de negócio: apenas exibe mensagens e aplica o estilo visual
 * compartilhado com {@link UsuarioDialog}.</p>
 */
final class Dialogos {

    private Dialogos() {
    }

    /** Exibe um erro modal com a mensagem traduzida da exceção informada. */
    static void erro(Window dono, String titulo, Throwable erro) {
        Alert alerta = criar(Alert.AlertType.ERROR, dono, titulo, null, mensagemDeErro(erro));
        alerta.showAndWait();
    }

    /** Exibe confirmação modal com os dados da carteira criada automaticamente pelo Anvil. */
    static void sucessoCarteiraCriada(Window dono, Carteira carteira, Usuario proprietario) {
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.setTitle("Carteira criada com sucesso");
        dialogo.setHeaderText("Conta Anvil atribuída automaticamente.");
        if (dono != null) {
            dialogo.initOwner(dono);
        }

        DialogPane painel = dialogo.getDialogPane();
        URL css = Dialogos.class.getResource("/css/tatu-wallet.css");
        if (css != null) {
            painel.getStylesheets().add(css.toExternalForm());
        }
        painel.getStyleClass().add("dialogo-tatu");
        painel.getButtonTypes().add(ButtonType.OK);
        Node ok = painel.lookupButton(ButtonType.OK);
        if (ok != null) {
            ok.getStyleClass().add("btn-primary");
        }

        String apelido = carteira.getApelido() != null ? carteira.getApelido() : "-";
        String donoTexto = proprietario.getNome() + " (" + proprietario.getEmail() + ")";
        Label lblEndereco = new Label("Endereço atribuído: " + carteira.getEndereco());
        lblEndereco.setWrapText(true);
        Button copiar = new Button("Copiar endereço");
        copiar.getStyleClass().add("btn-secondary");
        copiar.setOnAction(ev -> {
            ClipboardContent conteudo = new ClipboardContent();
            conteudo.putString(carteira.getEndereco());
            Clipboard.getSystemClipboard().setContent(conteudo);
            copiar.setText("Endereço copiado!");
        });

        VBox conteudo = new VBox(8,
                new Label("Apelido: " + apelido),
                new Label("Proprietário: " + donoTexto),
                new Label("Tipo: " + carteira.getTipo().name()),
                lblEndereco,
                copiar);
        conteudo.setPadding(new Insets(4, 0, 4, 0));
        painel.setContent(conteudo);
        dialogo.showAndWait();
    }

    /** Exibe uma confirmação modal; devolve true somente quando o usuário escolhe OK. */
    static boolean confirmar(Window dono, String titulo, String mensagem) {
        Alert alerta = criar(Alert.AlertType.CONFIRMATION, dono, titulo, null, mensagem);
        Optional<ButtonType> resposta = alerta.showAndWait();
        return resposta.isPresent() && resposta.get() == ButtonType.OK;
    }

    static boolean confirmarRemocao(Window dono, String titulo, String mensagem) {
        return Modal.confirmar(dono, titulo, null, Modal.rotulo(mensagem, "modal-mensagem"),
                "Remover", true);
    }

    /**
     * Traduz exceções conhecidas do backend para mensagens em português. As exceções de
     * negócio já carregam mensagens em português e são reaproveitadas.
     */
    static String mensagemDeErro(Throwable erro) {
        if (erro == null) {
            return "Erro inesperado.";
        }
        if (erro instanceof AnvilIndisponivelException) {
            return "Nó Anvil indisponível. Verifique se o Anvil está em execução e acessível.\n\nDetalhe: "
                    + erro.getMessage();
        }
        if (erro instanceof RpcException || erro instanceof BlockchainException) {
            return erro.getMessage();
        }
        if (erro instanceof ValidacaoException
                || erro instanceof RegistroNaoEncontradoException
                || erro instanceof RegistroDuplicadoException) {
            return erro.getMessage();
        }
        if (erro instanceof PersistenciaException) {
            return "Erro de persistência no banco de dados. Verifique se o PostgreSQL está ativo "
                    + "e se o schema foi aplicado.";
        }
        String detalhe = erro.getMessage();
        return "Erro inesperado: " + (detalhe == null ? erro.getClass().getSimpleName() : detalhe);
    }

    private static Alert criar(Alert.AlertType tipo, Window dono, String titulo,
                               String cabecalho, String mensagem) {
        Alert alerta = new Alert(tipo);
        alerta.setTitle(titulo);
        alerta.setHeaderText(cabecalho);
        alerta.setContentText(mensagem);
        if (dono != null) {
            alerta.initOwner(dono);
        }

        DialogPane painel = alerta.getDialogPane();
        URL css = Dialogos.class.getResource("/css/tatu-wallet.css");
        if (css != null) {
            painel.getStylesheets().add(css.toExternalForm());
        }
        painel.getStyleClass().add("dialogo-tatu");
        Node ok = painel.lookupButton(ButtonType.OK);
        if (ok != null) {
            ok.getStyleClass().add("btn-primary");
        }
        Node cancelar = painel.lookupButton(ButtonType.CANCEL);
        if (cancelar != null) {
            cancelar.getStyleClass().add("btn-secondary");
        }
        return alerta;
    }
}
