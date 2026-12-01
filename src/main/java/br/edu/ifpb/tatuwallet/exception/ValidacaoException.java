package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção unchecked lançada quando dados de entrada falham na validação de negócio.
 */
public class ValidacaoException extends RuntimeException {

    public ValidacaoException(String message) {
        super(message);
    }

    public ValidacaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
