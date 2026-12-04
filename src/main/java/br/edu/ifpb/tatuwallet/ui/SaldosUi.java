package br.edu.ifpb.tatuwallet.ui;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

final class SaldosUi {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private SaldosUi() { }

    static String resumir(BigDecimal valor) {
        BigDecimal arredondado = valor.setScale(4, RoundingMode.HALF_UP);
        if (valor.signum() > 0 && arredondado.signum() == 0) return "< 0,0001";
        return String.format(PT_BR, "%,.4f", arredondado);
    }

    static void indicarValorExato(Label rotulo, BigDecimal valor) {
        String exato = valor == null ? null : valor.stripTrailingZeros().toPlainString().replace('.', ',') + " ETH";
        rotulo.setTooltip(exato == null ? null : new Tooltip(exato));
        rotulo.setAccessibleHelp(exato);
    }
}
