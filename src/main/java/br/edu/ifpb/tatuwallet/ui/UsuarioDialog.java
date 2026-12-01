package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.net.URL;

/**
 * Diálogo modal para cadastro e edição de usuários (UC-01 e UC-03).
 *
 * <p>Componente apenas de entrada de dados: não chama services nem conhece regras de
 * negócio. Devolve um {@link Usuario} preenchido para que o controller decida qual caso
 * de uso executar. O botão Salvar permanece desabilitado enquanto o nome ou o e-mail
 * estiverem vazios, impedindo operações com campos obrigatórios em branco.</p>
 */
final class UsuarioDialog extends Dialog<Usuario> {

    private static final ButtonType TIPO_SALVAR = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);

    private final Usuario original;
    private final TextField campoNome = new TextField();
    private final TextField campoEmail = new TextField();

    /**
     * @param original usuário a editar (modo edição) ou null (modo cadastro)
     */
    UsuarioDialog(Usuario original) {
        this.original = original;
        boolean edicao = original != null;

        setTitle(edicao ? "Editar usuário" : "Novo usuário");
        setHeaderText(edicao
                ? "Atualize o nome e o e-mail do usuário #" + original.getId() + "."
                : "Informe o nome e o e-mail do usuário.");

        DialogPane painel = getDialogPane();
        aplicarEstilo(painel);
        painel.getButtonTypes().setAll(TIPO_SALVAR, ButtonType.CANCEL);
        painel.setPrefWidth(460.0);
        painel.setContent(montarFormulario());

        if (edicao) {
            campoNome.setText(original.getNome() == null ? "" : original.getNome());
            campoEmail.setText(original.getEmail() == null ? "" : original.getEmail());
        }

        Button salvar = (Button) painel.lookupButton(TIPO_SALVAR);
        salvar.getStyleClass().add("btn-primary");
        Button cancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
        cancelar.getStyleClass().add("btn-secondary");
        BooleanBinding camposVazios = campoNome.textProperty().isEmpty()
                .or(campoEmail.textProperty().isEmpty());
        salvar.disableProperty().bind(camposVazios);

        setResultConverter(tipo -> {
            if (tipo != TIPO_SALVAR) {
                return null;
            }
            Long id = edicao ? original.getId() : null;
            return new Usuario(id, campoNome.getText().trim(), campoEmail.getText().trim());
        });
    }

    private void aplicarEstilo(DialogPane painel) {
        URL css = UsuarioDialog.class.getResource("/css/tatu-wallet.css");
        if (css != null) {
            painel.getStylesheets().add(css.toExternalForm());
        }
        painel.getStyleClass().add("dialogo-tatu");
    }

    private GridPane montarFormulario() {
        Label rotuloNome = new Label("Nome:");
        rotuloNome.getStyleClass().add("rotulo-formulario");
        Label rotuloEmail = new Label("E-mail:");
        rotuloEmail.getStyleClass().add("rotulo-formulario");

        campoNome.setPromptText("Nome completo do usuário");
        campoEmail.setPromptText("exemplo@email.com");

        GridPane formulario = new GridPane();
        formulario.setHgap(12.0);
        formulario.setVgap(12.0);
        formulario.setPadding(new Insets(6.0, 0.0, 0.0, 0.0));

        ColumnConstraints colunaRotulos = new ColumnConstraints();
        colunaRotulos.setMinWidth(64.0);
        ColumnConstraints colunaCampos = new ColumnConstraints();
        colunaCampos.setHgrow(Priority.ALWAYS);
        formulario.getColumnConstraints().addAll(colunaRotulos, colunaCampos);

        GridPane.setHgrow(campoNome, Priority.ALWAYS);
        GridPane.setHgrow(campoEmail, Priority.ALWAYS);
        formulario.add(rotuloNome, 0, 0);
        formulario.add(campoNome, 1, 0);
        formulario.add(rotuloEmail, 0, 1);
        formulario.add(campoEmail, 1, 1);
        return formulario;
    }
}
