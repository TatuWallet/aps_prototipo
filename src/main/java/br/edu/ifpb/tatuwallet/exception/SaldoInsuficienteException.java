package br.edu.ifpb.tatuwallet.exception;

import java.math.BigDecimal;

/**
 * Exceção lançada quando o saldo disponível é insuficiente para realizar uma operação.
 */
public class SaldoInsuficienteException extends Exception {

    private final BigDecimal saldoDisponivel;
    private final BigDecimal valorSolicitado;

    public SaldoInsuficienteException(String message) {
        super(message);
        this.saldoDisponivel = null;
        this.valorSolicitado = null;
    }

    public SaldoInsuficienteException(String message, Throwable cause) {
        super(message, cause);
        this.saldoDisponivel = null;
        this.valorSolicitado = null;
    }

    public SaldoInsuficienteException(BigDecimal saldoDisponivel, BigDecimal valorSolicitado) {
        super("Saldo insuficiente: disponível " + saldoDisponivel + " ETH, solicitado " + valorSolicitado + " ETH.");
        this.saldoDisponivel = saldoDisponivel;
        this.valorSolicitado = valorSolicitado;
    }

    public BigDecimal getSaldoDisponivel() {
        return saldoDisponivel;
    }

    public BigDecimal getValorSolicitado() {
        return valorSolicitado;
    }
}
