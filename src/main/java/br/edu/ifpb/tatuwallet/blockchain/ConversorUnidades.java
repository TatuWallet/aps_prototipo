package br.edu.ifpb.tatuwallet.blockchain;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * Conversor de unidades Ethereum entre Wei, ETH e quantidades hexadecimais JSON-RPC.
 */
public class ConversorUnidades {

    private static final int ESCALA_ETH = 18;
    private static final BigDecimal WEI_POR_ETH = BigDecimal.TEN.pow(ESCALA_ETH);

    private ConversorUnidades() {
    }

    public static BigDecimal weiParaEth(BigInteger wei) {
        if (wei == null) {
            throw new IllegalArgumentException("O valor em wei não pode ser nulo.");
        }
        if (wei.signum() < 0) {
            throw new IllegalArgumentException("O valor em wei não pode ser negativo.");
        }
        return new BigDecimal(wei).divide(WEI_POR_ETH, ESCALA_ETH, RoundingMode.UNNECESSARY);
    }

    public static BigInteger ethParaWei(BigDecimal eth) {
        if (eth == null) {
            throw new IllegalArgumentException("O valor em ETH não pode ser nulo.");
        }
        if (eth.signum() < 0) {
            throw new IllegalArgumentException("O valor em ETH não pode ser negativo.");
        }
        BigDecimal normalizado = eth.stripTrailingZeros();
        if (normalizado.scale() > ESCALA_ETH) {
            throw new IllegalArgumentException("O valor em ETH não pode ter mais de 18 casas decimais.");
        }
        return normalizado.multiply(WEI_POR_ETH).toBigIntegerExact();
    }

    public static BigInteger hexParaBigInteger(String hex) {
        if (hex == null || hex.isBlank()) {
            throw new IllegalArgumentException("O valor hexadecimal não pode ser nulo ou vazio.");
        }
        String limpo = hex.trim();
        if (!limpo.startsWith("0x") && !limpo.startsWith("0X")) {
            throw new IllegalArgumentException("Valor hexadecimal deve começar com 0x: " + hex);
        }
        String digitos = limpo.substring(2);
        if (digitos.isEmpty()) {
            return BigInteger.ZERO;
        }
        try {
            return new BigInteger(digitos, 16);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor hexadecimal inválido: " + hex, e);
        }
    }

    public static String bigIntegerParaHex(BigInteger valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor numérico não pode ser nulo.");
        }
        if (valor.signum() < 0) {
            throw new IllegalArgumentException("O valor numérico não pode ser negativo.");
        }
        if (valor.equals(BigInteger.ZERO)) {
            return "0x0";
        }
        return "0x" + valor.toString(16);
    }
}
