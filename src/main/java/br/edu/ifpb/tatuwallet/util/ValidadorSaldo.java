package br.edu.ifpb.tatuwallet.util;

import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;

import java.math.BigDecimal;

/**
 * Utilitário para validação de saldo suficiente antes de operações de transferência.
 */
public class ValidadorSaldo {

    private ValidadorSaldo() {
    }

    public static void verificar(BigDecimal saldoEth, BigDecimal valorEth) throws SaldoInsuficienteException {
        if (valorEth == null || valorEth.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor da operação deve ser maior que zero.");
        }
        if (saldoEth == null) {
            throw new IllegalArgumentException("O saldo disponível não pode ser nulo.");
        }
        if (saldoEth.compareTo(valorEth) < 0) {
            throw new SaldoInsuficienteException(saldoEth, valorEth);
        }
    }
}
