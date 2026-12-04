package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

import java.net.URL;
import java.util.List;

final class CarteiraDialog extends Dialog<CarteiraDialog.Dados> {

    record Dados(Usuario usuario, String endereco, TipoCarteira tipo, String apelido) { }

    private static final ButtonType TIPO_SALVAR = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);

    private final ComboBox<Usuario> proprietario;
    private final ComboBox<TipoCarteira> tipo;
    private final TextField endereco = new TextField();
    private final Label rotuloEndereco = new Label("Endereço Ethereum");
    private final Label explicacaoAnvil = new Label(
            "O endereço Ethereum será atribuído automaticamente a partir de uma conta disponível no nó Anvil.");
    private final TextField apelido = new TextField();
    private final Button botaoSalvar;

    CarteiraDialog(Window owner, Carteira existente, List<Usuario> usuarios) {
        this(owner, existente, usuarios, null);
    }

    CarteiraDialog(Window owner, Carteira existente, List<Usuario> usuarios, Usuario proprietarioPadrao) {
        boolean edicao = existente != null;
        setTitle(edicao ? "Editar carteira" : "Nova carteira");
        setHeaderText(edicao
                ? "Altere o apelido da carteira."
                : "Selecione o proprietário e o tipo de carteira.");
        if (owner != null) {
            initOwner(owner);
        }

        DialogPane painel = getDialogPane();
        aplicarEstilo(painel);
        painel.setPrefWidth(480.0);
        painel.getButtonTypes().addAll(ButtonType.CANCEL, TIPO_SALVAR);

        this.proprietario = criarComboUsuarios(usuarios);
        this.tipo = new ComboBox<>(FXCollections.observableArrayList(TipoCarteira.values()));
        this.tipo.setMaxWidth(Double.MAX_VALUE);

        endereco.setPromptText("0x...");
        endereco.setEditable(!edicao);
        apelido.setPromptText("Opcional (ex.: Principal)");
        explicacaoAnvil.getStyleClass().add("texto-mudo");
        explicacaoAnvil.setWrapText(true);

        if (edicao) {
            proprietario.setValue(existente.getUsuario());
            proprietario.setDisable(true);
            endereco.setText(existente.getEndereco());
            tipo.setValue(existente.getTipo());
            tipo.setDisable(true);
            apelido.setText(existente.getApelido());
        } else {
            Usuario inicial = proprietarioPadrao != null ? proprietarioPadrao
                    : (usuarios.isEmpty() ? null : usuarios.get(0));
            proprietario.setValue(inicial);
            tipo.setValue(TipoCarteira.CRIADA);
        }

        configurarVisibilidadeDinamica(edicao);
        painel.setContent(montarFormulario(edicao, existente));

        this.botaoSalvar = (Button) painel.lookupButton(TIPO_SALVAR);
        botaoSalvar.getStyleClass().add("btn-primary");
        Button botaoCancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
        botaoCancelar.getStyleClass().add("cancel-button");

        botaoSalvar.addEventFilter(ActionEvent.ACTION, evento -> validarAntesDeSalvar(evento, owner, edicao));
        setResultConverter(botao -> botao == TIPO_SALVAR
                ? new Dados(proprietario.getValue(),
                tipo.getValue() == TipoCarteira.IMPORTADA ? endereco.getText().trim() : null,
                tipo.getValue(),
                apelido.getText())
                : null);
    }

    private void configurarVisibilidadeDinamica(boolean edicao) {
        if (edicao) {
            explicacaoAnvil.setVisible(false);
            explicacaoAnvil.setManaged(false);
            return;
        }
        BooleanBinding ehImportada = tipo.valueProperty().isEqualTo(TipoCarteira.IMPORTADA);
        rotuloEndereco.visibleProperty().bind(ehImportada);
        rotuloEndereco.managedProperty().bind(ehImportada);
        endereco.visibleProperty().bind(ehImportada);
        endereco.managedProperty().bind(ehImportada);

        BooleanBinding ehCriada = tipo.valueProperty().isEqualTo(TipoCarteira.CRIADA);
        explicacaoAnvil.visibleProperty().bind(ehCriada);
        explicacaoAnvil.managedProperty().bind(ehCriada);

        tipo.valueProperty().addListener((obs, antigo, novo) -> {
            if (getDialogPane().getScene() != null && getDialogPane().getScene().getWindow() != null) {
                getDialogPane().getScene().getWindow().sizeToScene();
            }
        });
    }

    private GridPane montarFormulario(boolean edicao, Carteira existente) {
        GridPane formulario = new GridPane();
        formulario.setHgap(12);
        formulario.setVgap(12);
        formulario.setPadding(new Insets(4, 0, 4, 0));

        ColumnConstraints colRotulo = new ColumnConstraints();
        colRotulo.setMinWidth(130);
        ColumnConstraints colCampo = new ColumnConstraints();
        colCampo.setHgrow(Priority.ALWAYS);
        formulario.getColumnConstraints().addAll(colRotulo, colCampo);

        int linha = 0;
        if (edicao) {
            formulario.add(rotulo("Endereço"), 0, linha);
            formulario.add(new Label(existente.getEndereco()), 1, linha++);
        } else {
            formulario.add(rotulo("Proprietário"), 0, linha);
            formulario.add(proprietario, 1, linha++);
        }
        formulario.add(rotulo("Tipo"), 0, linha);
        formulario.add(tipo, 1, linha++);

        if (!edicao) {
            formulario.add(explicacaoAnvil, 1, linha++);
            formulario.add(rotuloEndereco, 0, linha);
            formulario.add(endereco, 1, linha++);
        }
        formulario.add(rotulo("Apelido"), 0, linha);
        formulario.add(apelido, 1, linha);
        return formulario;
    }

    private void validarAntesDeSalvar(ActionEvent evento, Window owner, boolean edicao) {
        String mensagemErro = null;
        if (tipo.getValue() == null || (!edicao && proprietario.getValue() == null)) {
            mensagemErro = "Selecione o proprietário e o tipo da carteira.";
        } else if (!edicao && tipo.getValue() == TipoCarteira.IMPORTADA) {
            String valorEndereco = endereco.getText() == null ? "" : endereco.getText().trim();
            if (valorEndereco.isEmpty()) {
                mensagemErro = "Informe o endereço Ethereum para carteira IMPORTADA.";
            } else if (!ValidadorEndereco.ehValido(valorEndereco)) {
                mensagemErro = "Endereço Ethereum inválido. Informe 0x seguido de 40 caracteres hexadecimais.";
            }
        } else if (apelido.getText() != null && apelido.getText().trim().length() > 100) {
            mensagemErro = "O apelido da carteira deve ter no máximo 100 caracteres.";
        }

        if (mensagemErro != null) {
            evento.consume();
            Alert alerta = new Alert(Alert.AlertType.WARNING, mensagemErro, ButtonType.OK);
            alerta.setTitle("Dados inválidos");
            if (owner != null) {
                alerta.initOwner(owner);
            }
            alerta.showAndWait();
        }
    }

    private ComboBox<Usuario> criarComboUsuarios(List<Usuario> usuarios) {
        ComboBox<Usuario> combo = new ComboBox<>(FXCollections.observableArrayList(usuarios));
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(Usuario item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : item.getNome() + " (" + item.getEmail() + ")");
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Usuario item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : item.getNome() + " (" + item.getEmail() + ")");
            }
        });
        return combo;
    }

    private static Label rotulo(String texto) {
        Label label = new Label(texto);
        label.getStyleClass().add("rotulo-formulario");
        return label;
    }

    private static void aplicarEstilo(DialogPane painel) {
        URL css = CarteiraDialog.class.getResource("/css/tatu-wallet.css");
        if (css != null) {
            painel.getStylesheets().add(css.toExternalForm());
        }
        painel.getStyleClass().add("dialogo-tatu");
    }

    ComboBox<Usuario> getProprietarioCombo() { return proprietario; }
    ComboBox<TipoCarteira> getTipoCombo() { return tipo; }
    TextField getEnderecoField() { return endereco; }
    Label getExplicacaoAnvilLabel() { return explicacaoAnvil; }
    TextField getApelidoField() { return apelido; }
    Button getBotaoSalvar() { return botaoSalvar; }
}
