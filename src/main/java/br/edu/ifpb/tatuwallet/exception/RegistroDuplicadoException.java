package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção lançada quando uma operação viola restrição de unicidade (SQLState 23505).
 */
public class RegistroDuplicadoException extends PersistenciaException {

    public RegistroDuplicadoException(String message) {
        super(message);
    }

    public RegistroDuplicadoException(String message, Throwable cause) {
        super(message, cause);
    }
}
