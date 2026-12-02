package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/** Formulário de cotação; a validação de negócio permanece no CotacaoService. */
final class CotacaoDialog {

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final Dialog<PrecoHistorico> dialogo = new Dialog<>();
    private final ComboBox<Criptomoeda> criptomoeda = new ComboBox<>();
    private final TextField preco = new TextField();
    private final DatePicker data = new DatePicker();
    private final TextField hora = new TextField();
    private final PrecoHistorico existente;

    CotacaoDialog(Window dono, List<Criptomoeda> criptomoedas, PrecoHistorico existente) {
        this.existente = existente;
        dialogo.setTitle(existente == null ? "Nova cotação" : "Editar cotação");
        dialogo.setHeaderText(existente == null ? "Informe os dados da cotação manual" : "Atualize preço e data/hora");
        if (dono != null) dialogo.initOwner(dono);

        DialogPane painel = dialogo.getDialogPane();
        painel.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Button salvar = (Button) painel.lookupButton(ButtonType.OK);
        salvar.setText("Salvar");
        ((Button) painel.lookupButton(ButtonType.CANCEL)).setText("Cancelar");
        painel.getStyleClass().add("dialogo-tatu");
        var css = getClass().getResource("/css/tatu-wallet.css");
        if (css != null) painel.getStylesheets().add(css.toExternalForm());

        criptomoeda.getItems().setAll(criptomoedas);
        criptomoeda.setPromptText("Selecione uma criptomoeda");
        criptomoeda.setMaxWidth(Double.MAX_VALUE);
        criptomoeda.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Criptomoeda item) {
                return item == null ? "" : item.getSimbolo() + " — " + item.getNome();
            }
            @Override public Criptomoeda fromString(String texto) { return null; }
        });
        preco.setPromptText("Ex.: 1234,56");
        data.setMaxWidth(Double.MAX_VALUE);
        hora.setPromptText("HH:mm");
        hora.setText("12:00");

        if (existente != null) {
            criptomoeda.setValue(criptomoedas.stream()
                    .filter(item -> item.getId().equals(existente.getCriptomoeda().getId()))
                    .findFirst().orElse(null));
            criptomoeda.setDisable(true);
            preco.setText(existente.getPreco().toPlainString());
            data.setValue(existente.getDataHora().toLocalDate());
            hora.setText(existente.getDataHora().toLocalTime().format(FORMATO_HORA));
        } else {
            data.setValue(LocalDate.now());
        }

        GridPane grade = new GridPane();
        grade.setHgap(12);
        grade.setVgap(10);
        grade.setPadding(new Insets(8, 4, 4, 4));
        grade.addRow(0, new Label("Criptomoeda"), criptomoeda);
        grade.addRow(1, new Label("Preço"), preco);
        grade.addRow(2, new Label("Data"), data);
        grade.addRow(3, new Label("Hora"), hora);
        painel.setContent(grade);

        salvar.addEventFilter(javafx.event.ActionEvent.ACTION, evento -> {
            try {
                criarResultado();
            } catch (IllegalArgumentException erro) {
                Dialogos.erro(dono, "Dados inválidos", erro);
                evento.consume();
            }
        });
        dialogo.setResultConverter(botao -> {
            if (botao != ButtonType.OK) return null;
            return criarResultado();
        });
    }

    private PrecoHistorico criarResultado() {
            if (criptomoeda.getValue() == null) throw new IllegalArgumentException("Selecione uma criptomoeda.");
            String textoPreco = preco.getText().trim().replace(',', '.');
            BigDecimal valor;
            try {
                valor = new BigDecimal(textoPreco);
            } catch (NumberFormatException erro) {
                throw new IllegalArgumentException("Informe um preço válido usando algarismos e separador decimal.");
            }
            if (data.getValue() == null) throw new IllegalArgumentException("Informe a data da cotação.");
            LocalTime horario;
            try {
                horario = LocalTime.parse(hora.getText().trim(), FORMATO_HORA);
            } catch (DateTimeParseException erro) {
                throw new IllegalArgumentException("Informe a hora no formato HH:mm.");
            }
            return new PrecoHistorico(existente == null ? null : existente.getId(), criptomoeda.getValue(),
                    valor, LocalDateTime.of(data.getValue(), horario));
    }

    Optional<PrecoHistorico> showAndWait() {
        return dialogo.showAndWait();
    }
}