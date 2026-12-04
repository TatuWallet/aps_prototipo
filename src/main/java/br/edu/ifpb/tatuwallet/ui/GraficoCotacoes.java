package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Tooltip;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

final class GraficoCotacoes {
    private static final DateTimeFormatter DATA_HORA = new DateTimeFormatterBuilder()
            .appendPattern("dd/MM/uuuu HH:mm:ss")
            .appendFraction(ChronoField.NANO_OF_SECOND, 0, 6, true).toFormatter();

    private GraficoCotacoes() { }

    static String dataHora(LocalDateTime dataHora) {
        return dataHora.format(DATA_HORA);
    }

    static LineChart<Number, Number> criar(List<PrecoHistorico> registros) {
        LocalDateTime inicio = registros.get(0).getDataHora();
        LocalDateTime fim = registros.get(registros.size() - 1).getDataHora();
        long intervalo = ChronoUnit.MICROS.between(inicio, fim);
        boolean variosDias = !inicio.toLocalDate().equals(fim.toLocalDate())
                || (intervalo == 0 && !inicio.minusMinutes(1).toLocalDate().equals(inicio.plusMinutes(1).toLocalDate()));
        String horario = intervalo > 0 && intervalo < 1_000_000L ? "HH:mm:ss.SSSSSS"
                : intervalo < 86_400_000_000L ? "HH:mm:ss" : "HH:mm";
        DateTimeFormatter escala = DateTimeFormatter.ofPattern(variosDias ? "dd/MM/uu " + horario : horario);

        NumberAxis tempo = intervalo == 0
                ? new NumberAxis(-60_000_000, 60_000_000, 30_000_000) : new NumberAxis();
        tempo.setForceZeroInRange(false);
        tempo.setMinorTickVisible(false);
        tempo.setLabel(variosDias ? "Data e hora" : inicio.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")));
        tempo.setTickLabelFormatter(formatador(n -> inicio.plus(Math.round(n.doubleValue()), ChronoUnit.MICROS)
                .format(escala)));

        NumberAxis valores = new NumberAxis();
        valores.setForceZeroInRange(false);
        valores.setMinorTickVisible(false);
        valores.setLabel("Valor em BRL");
        NumberFormat numeros = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR"));
        numeros.setMaximumFractionDigits(8);
        valores.setTickLabelFormatter(formatador(n -> numeros.format(BigDecimal.valueOf(n.doubleValue()))));

        LineChart<Number, Number> grafico = new LineChart<>(tempo, valores);
        grafico.setId("grafico-cotacoes");
        grafico.getStyleClass().add("cripto-chart");
        grafico.setAnimated(false);
        grafico.setLegendVisible(false);
        grafico.setAxisSortingPolicy(LineChart.SortingPolicy.NONE);
        grafico.setPrefHeight(305);
        grafico.setMinHeight(270);
        grafico.setMaxHeight(340);
        grafico.setAccessibleText("Gráfico de cotações manuais em reais. Os valores exatos estão no histórico.");

        XYChart.Series<Number, Number> serie = new XYChart.Series<>();
        for (PrecoHistorico registro : registros) {
            var ponto = new XYChart.Data<Number, Number>(ChronoUnit.MICROS.between(inicio, registro.getDataHora()),
                    registro.getPreco().doubleValue());
            String texto = dataHora(registro.getDataHora()) + "\n" + MoedasUi.reais(registro.getPreco());
            ponto.nodeProperty().addListener((prop, anterior, no) -> {
                if (no != null) Tooltip.install(no, new Tooltip(texto));
            });
            serie.getData().add(ponto);
        }
        grafico.getData().add(serie);
        return grafico;
    }

    private static StringConverter<Number> formatador(Function<Number, String> converter) {
        return new StringConverter<>() {
            @Override public String toString(Number valor) { return converter.apply(valor); }
            @Override public Number fromString(String texto) { throw new UnsupportedOperationException(); }
        };
    }
}
