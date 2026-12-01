package br.edu.ifpb.tatuwallet.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorEnderecoTest {

    @Test
    void deveAceitarEnderecosValidosEmMinusculoMaiusculoEMisturado() {
        assertTrue(ValidadorEndereco.ehValido("0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"));
        assertTrue(ValidadorEndereco.ehValido("0xAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"));
        assertTrue(ValidadorEndereco.ehValido("0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266"));
    }

    @Test
    void deveRejeitarEnderecosInvalidos() {
        assertFalse(ValidadorEndereco.ehValido(null));
        assertFalse(ValidadorEndereco.ehValido(""));
        assertFalse(ValidadorEndereco.ehValido("   "));
        assertFalse(ValidadorEndereco.ehValido("f39Fd6e51aad88F6F4ce6aB8827279cffFb92266"));
        assertFalse(ValidadorEndereco.ehValido("0x1234"));
        assertFalse(ValidadorEndereco.ehValido("0x" + "a".repeat(41)));
        assertFalse(ValidadorEndereco.ehValido("0x" + "g".repeat(40)));
    }

    @Test
    void deveNormalizarParaMinusculasOuLancarParaInvalido() {
        String misto = "0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266";
        assertEquals("0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266", ValidadorEndereco.normalizar(misto));

        assertThrows(IllegalArgumentException.class, () -> ValidadorEndereco.normalizar("invalido"));
    }
}
