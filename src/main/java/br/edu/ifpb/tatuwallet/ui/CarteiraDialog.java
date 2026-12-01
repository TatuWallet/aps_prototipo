package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.List;

final class CarteiraDialog extends Dialog<CarteiraDialog.Dados> {
    record Dados(Usuario usuario, String endereco, TipoCarteira tipo, String apelido) { }

    CarteiraDialog(Window owner, Carteira existente, List<Usuario> usuarios) {
        setTitle(existente == null ? "Nova carteira" : "Editar carteira");
        setHeaderText(existente == null ? "Informe os dados da carteira Ethereum." : "Altere o tipo e o apelido da carteira.");
        if (owner != null) initOwner(owner);
        getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE));

        ComboBox<Usuario> proprietario = new ComboBox<>(FXCollections.observableArrayList(usuarios));
        proprietario.setMaxWidth(Double.MAX_VALUE);
        proprietario.setCellFactory(lista -> new ListCell<>() {
            @Override protected void updateItem(Usuario item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : item.getNome() + " (" + item.getEmail() + ")");
            }
        });
        proprietario.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Usuario item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : item.getNome() + " (" + item.getEmail() + ")");
            }
        });
        TextField endereco = new TextField();
        endereco.setPromptText("0x…");
        endereco.setEditable(existente == null);
        ComboBox<TipoCarteira> tipo = new ComboBox<>(FXCollections.observableArrayList(TipoCarteira.values()));
        TextField apelido = new TextField();
        apelido.setPromptText("Opcional");
        if (existente != null) {
            proprietario.setValue(existente.getUsuario());
            proprietario.setDisable(true);
            endereco.setText(existente.getEndereco());
            tipo.setValue(existente.getTipo());
            apelido.setText(existente.getApelido());
        }

        GridPane formulario = new GridPane();
        formulario.setHgap(12); formulario.setVgap(12);
        int linha = 0;
        if (existente == null) {
            formulario.add(new Label("Proprietário"), 0, linha); formulario.add(proprietario, 1, linha++);
            formulario.add(new Label("Endereço Ethereum"), 0, linha); formulario.add(endereco, 1, linha++);
        } else {
            formulario.add(new Label("Endereço"), 0, linha); formulario.add(new Label(existente.getEndereco()), 1, linha++);
        }
        formulario.add(new Label("Tipo"), 0, linha); formulario.add(tipo, 1, linha++);
        formulario.add(new Label("Apelido"), 0, linha); formulario.add(apelido, 1, linha);
        getDialogPane().setContent(formulario);

        Button salvar = (Button) getDialogPane().lookupButton(getDialogPane().getButtonTypes().get(1));
        salvar.addEventFilter(javafx.event.ActionEvent.ACTION, evento -> {
            if (tipo.getValue() == null || (existente == null && proprietario.getValue() == null)
                    || (existente == null && endereco.getText().isBlank())) {
                evento.consume();
                Alert alerta = new Alert(Alert.AlertType.WARNING, "Selecione o tipo, o proprietário e informe o endereço.", ButtonType.OK);
                alerta.setTitle("Dados incompletos");
                if (owner != null) alerta.initOwner(owner);
                alerta.showAndWait();
            }
        });
        setResultConverter(botao -> botao.getButtonData() == ButtonBar.ButtonData.OK_DONE
                ? new Dados(proprietario.getValue(), endereco.getText(), tipo.getValue(), apelido.getText()) : null);
    }
}