package br.edu.ifpb.tatuwallet.exception;

/**
 * Exceção lançada quando o nó Ethereum retorna um objeto "error" numa chamada JSON-RPC.
 */
public class RpcException extends BlockchainException {

    private final int codigo;
    private final String mensagemRpc;

    public RpcException(int codigo, String mensagemRpc) {
        super("Erro JSON-RPC (" + codigo + "): " + mensagemRpc);
        this.codigo = codigo;
        this.mensagemRpc = mensagemRpc;
    }

    public int getCodigo() {
        return codigo;
    }

    public String getMensagemRpc() {
        return mensagemRpc;
    }
}
