package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção base unchecked para falhas na integração com a blockchain.
 */
public class BlockchainException extends RuntimeException {

    public BlockchainException(String message) {
        super(message);
    }

    public BlockchainException(String message, Throwable cause) {
        super(message, cause);
    }
}
