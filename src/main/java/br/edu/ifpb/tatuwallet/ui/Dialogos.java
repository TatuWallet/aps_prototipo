package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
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

    /** Exibe uma confirmação modal; devolve true somente quando o usuário escolhe OK. */
    static boolean confirmar(Window dono, String titulo, String mensagem) {
        Alert alerta = criar(Alert.AlertType.CONFIRMATION, dono, titulo, null, mensagem);
        Optional<ButtonType> resposta = alerta.showAndWait();
        return resposta.isPresent() && resposta.get() == ButtonType.OK;
    }

    /**
     * Traduz exceções conhecidas do backend para mensagens em português. As exceções de
     * negócio já carregam mensagens em português e são reaproveitadas.
     */
    static String mensagemDeErro(Throwable erro) {
        if (erro == null) {
            return "Erro inesperado.";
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
        painel.lookupButton(ButtonType.OK).getStyleClass().add("btn-primary");
        painel.lookupButton(ButtonType.CANCEL).getStyleClass().add("btn-secondary");
        return alerta;
    }
}
