package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

final class CarteiraDialog extends VBox {
    record Dados(Usuario usuario, String endereco, TipoCarteira tipo, String apelido) { }

    private final Usuario usuario;
    private final Carteira existente;
    private final TextField apelido = new TextField();
    private final TextField endereco = new TextField();
    private final ToggleButton criar = new ToggleButton("Criar carteira");
    private final ToggleButton importar = new ToggleButton("Importar carteira");
    private final VBox campoEndereco = campo("Endereço Ethereum", endereco);
    private final Label orientacao = Modal.rotulo("", "texto-mudo");

    CarteiraDialog(Usuario usuario, Carteira existente, Button copiar) {
        super(12);
        this.usuario = usuario;
        this.existente = existente;
        apelido.setId("apelido-carteira");
        apelido.setPromptText("Ex.: Carteira de uso diário");
        endereco.setId("endereco-carteira");
        endereco.setPromptText("0x…");
        endereco.getStyleClass().add("monoespacado");

        if (existente != null) {
            apelido.setText(existente.getApelido());
            Label enderecoFixo = Modal.rotulo(existente.getEndereco(), "monoespacado");
            Label rotuloEndereco = Modal.rotulo("Endereço Ethereum", "campo-rotulo");
            HBox.setHgrow(rotuloEndereco, Priority.ALWAYS);
            rotuloEndereco.setMaxWidth(Double.MAX_VALUE);
            HBox linha = new HBox(8, rotuloEndereco, copiar);
            linha.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(campo("Apelido", apelido),
                    new VBox(3, linha, enderecoFixo),
                    new VBox(5, Modal.rotulo("Tipo", "campo-rotulo"),
                            Indicadores.criar(existente.getTipo())));
        } else {
            ToggleGroup modos = new ToggleGroup();
            criar.setId("modo-criar");
            importar.setId("modo-importar");
            for (ToggleButton botao : new ToggleButton[] {criar, importar}) {
                botao.setToggleGroup(modos);
                botao.getStyleClass().add("modo-carteira");
                botao.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(botao, Priority.ALWAYS);
                botao.setOnAction(e -> {
                    botao.setSelected(true);
                    atualizarModo();
                });
            }
            criar.setSelected(true);
            getChildren().addAll(new HBox(10, criar, importar), campo("Apelido", apelido), orientacao);
            atualizarModo();
        }
    }

    private void atualizarModo() {
        if (importar.isSelected()) {
            if (!getChildren().contains(campoEndereco)) {
                getChildren().add(getChildren().indexOf(orientacao), campoEndereco);
            }
            orientacao.setText("Use um endereço Ethereum válido com 42 caracteres. "
                    + "Carteiras importadas não podem realizar envios.");
        } else {
            getChildren().remove(campoEndereco);
            orientacao.setText("O endereço será atribuído automaticamente pelo Anvil.");
        }
    }

    Dados dados() {
        TipoCarteira tipo = existente != null ? existente.getTipo()
                : importar.isSelected() ? TipoCarteira.IMPORTADA : TipoCarteira.CRIADA;
        String valorEndereco = null;
        if (existente == null && tipo == TipoCarteira.IMPORTADA) {
            valorEndereco = endereco.getText().trim();
            if (!ValidadorEndereco.ehValido(valorEndereco)) {
                throw new IllegalArgumentException("Informe um endereço Ethereum válido com 42 caracteres.");
            }
        }
        return new Dados(usuario, valorEndereco, tipo, apelido.getText());
    }

    static VBox campo(String nome, TextField entrada) {
        Label rotulo = Modal.rotulo(nome, "campo-rotulo");
        rotulo.setLabelFor(entrada);
        return new VBox(6, rotulo, entrada);
    }
}
