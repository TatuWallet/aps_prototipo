package br.edu.ifpb.tatuwallet.util;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Utilitário para validação e normalização de endereços Ethereum.
 */
public class ValidadorEndereco {

    private static final Pattern PADRAO_ENDERECO = Pattern.compile("^0x[0-9a-fA-F]{40}$");

    private ValidadorEndereco() {
    }

    public static boolean ehValido(String endereco) {
        if (endereco == null || endereco.isEmpty()) {
            return false;
        }
        return PADRAO_ENDERECO.matcher(endereco).matches();
    }

    public static String normalizar(String endereco) {
        if (!ehValido(endereco)) {
            throw new IllegalArgumentException("Endereço Ethereum inválido: " + endereco);
        }
        return endereco.toLowerCase(Locale.ROOT);
    }
}
