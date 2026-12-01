package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção genérica para falhas na camada de persistência JDBC.
 */
public class PersistenciaException extends RuntimeException {

    public PersistenciaException(String message) {
        super(message);
    }

    public PersistenciaException(String message, Throwable cause) {
        super(message, cause);
    }
}
