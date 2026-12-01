package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção lançada quando o nó Anvil está inacessível ou excede o tempo limite de conexão/requisição.
 */
public class AnvilIndisponivelException extends BlockchainException {

    public AnvilIndisponivelException(String message) {
        super(message);
    }

    public AnvilIndisponivelException(String message, Throwable cause) {
        super(message, cause);
    }
}
