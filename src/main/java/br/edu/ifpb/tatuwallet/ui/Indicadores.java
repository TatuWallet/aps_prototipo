package br.edu.ifpb.tatuwallet.ui;

import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;

import java.util.Locale;

final class Indicadores {
    private Indicadores() {
    }

    static <S, T> void usarEm(TableColumn<S, T> coluna) {
        coluna.setCellFactory(ignorada -> new TableCell<>() {
            private final Label indicador = new Label();

            @Override
            protected void updateItem(T item, boolean vazio) {
                super.updateItem(item, vazio);
                if (vazio || item == null) {
                    setGraphic(null);
                    return;
                }
                configurar(indicador, item);
                setGraphic(indicador);
            }
        });
    }

    static Label criar(Enum<?> valor) {
        Label indicador = new Label();
        configurar(indicador, valor);
        return indicador;
    }

    static void configurar(Label indicador, Object item) {
        String estado = item instanceof Enum<?> valor ? valor.name() : item.toString();
        indicador.setText(estado);
        indicador.getStyleClass().setAll("label", "estado",
                "estado-" + estado.toLowerCase(Locale.ROOT));
    }
}
