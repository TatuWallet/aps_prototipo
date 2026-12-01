package br.edu.ifpb.tatuwallet.blockchain;

import br.edu.ifpb.tatuwallet.model.StatusTransacao;

import java.math.BigInteger;

/**
 * Representa o recibo resumido de uma transação minerada obtido via eth_getTransactionReceipt.
 */
public record ReciboTransacao(String hash, StatusTransacao status, BigInteger numeroBloco) {
}
