package br.edu.ifpb.tatuwallet.util;

import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorSaldoTest {

    @Test
    void devePassarQuandoSaldoForIgualOuMaiorQueValor() {
        assertDoesNotThrow(() -> ValidadorSaldo.verificar(new BigDecimal("2.5"), new BigDecimal("2.5")));
        assertDoesNotThrow(() -> ValidadorSaldo.verificar(new BigDecimal("10.0"), new BigDecimal("2.5")));
    }

    @Test
    void deveLancarSaldoInsuficienteQuandoSaldoForMenor() {
        SaldoInsuficienteException ex = assertThrows(
                SaldoInsuficienteException.class,
                () -> ValidadorSaldo.verificar(new BigDecimal("0.5"), new BigDecimal("1.0"))
        );
        assertEquals(0, new BigDecimal("0.5").compareTo(ex.getSaldoDisponivel()));
        assertEquals(0, new BigDecimal("1.0").compareTo(ex.getValorSolicitado()));
    }

    @Test
    void deveLancarIllegalArgumentParaValorZeroOuNegativo() {
        assertThrows(IllegalArgumentException.class, () -> ValidadorSaldo.verificar(BigDecimal.TEN, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> ValidadorSaldo.verificar(BigDecimal.TEN, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> ValidadorSaldo.verificar(BigDecimal.TEN, null));
    }
}
