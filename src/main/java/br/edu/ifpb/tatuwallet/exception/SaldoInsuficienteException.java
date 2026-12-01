package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção lançada quando o saldo disponível é insuficiente para realizar uma operação.
 */
public class SaldoInsuficienteException extends Exception {

    public SaldoInsuficienteException(String message) {
        super(message);
    }

    public SaldoInsuficienteException(String message, Throwable cause) {
        super(message, cause);
    }
}
