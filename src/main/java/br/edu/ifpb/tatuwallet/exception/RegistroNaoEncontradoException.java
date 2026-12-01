package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção unchecked lançada quando um registro solicitado não é encontrado.
 */
public class RegistroNaoEncontradoException extends RuntimeException {

    public RegistroNaoEncontradoException(String message) {
        super(message);
    }

    public RegistroNaoEncontradoException(String message, Throwable cause) {
        super(message, cause);
    }
}
