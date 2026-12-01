package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção lançada quando uma operação viola integridade referencial / chave estrangeira (SQLState 23503).
 */
public class IntegridadeReferencialException extends PersistenciaException {

    public IntegridadeReferencialException(String message) {
        super(message);
    }

    public IntegridadeReferencialException(String message, Throwable cause) {
        super(message, cause);
    }
}
