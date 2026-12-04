package br.edu.ifpb.tatuwallet.config;

import java.util.Locale;

/** Modos locais suportados pela aplicação; não representa configuração de produção. */
public enum ModoExecucao {
    DEVELOPMENT,
    PORTABLE;

    static ModoExecucao parse(String valor) {
        if (valor == null || valor.isBlank()) return DEVELOPMENT;
        return switch (valor.trim().toLowerCase(Locale.ROOT)) {
            case "development" -> DEVELOPMENT;
            case "portable" -> PORTABLE;
            default -> throw new IllegalArgumentException(
                    "TATUWALLET_MODE inválido. Valores aceitos: development ou portable.");
        };
    }
}