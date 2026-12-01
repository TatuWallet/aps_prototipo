package br.edu.ifpb.tatuwallet.blockchain;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Conversor de unidades Ethereum entre Wei e ETH.
 */
public class ConversorUnidades {

    private ConversorUnidades() {
    }

    public static BigDecimal weiParaEth(BigInteger wei) {
        throw new UnsupportedOperationException("Conversão de Wei para ETH ainda não implementada.");
    }

    public static BigInteger ethParaWei(BigDecimal eth) {
        throw new UnsupportedOperationException("Conversão de ETH para Wei ainda não implementada.");
    }
}
