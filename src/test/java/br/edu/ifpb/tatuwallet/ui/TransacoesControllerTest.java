package br.edu.ifpb.tatuwallet.ui;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransacoesControllerTest {
    @Test
    void aceitaSeparadoresDecimaisEPreservaWeiNaApresentacao() {
        var esperado = new BigDecimal("0.000000000000000001");
        assertEquals(esperado, TransacoesController.interpretarValor(" 0,000000000000000001 "));
        assertEquals(esperado, TransacoesController.interpretarValor("0.000000000000000001"));
        assertEquals("0,000000000000000001 ETH", TransacoesController.formatarEth(esperado));
        assertEquals("0 ETH", TransacoesController.formatarEth(BigDecimal.ZERO));
    }

    @Test
    void rejeitaValoresInvalidosOuForaDaPrecisaoPersistida() {
        for (String texto : List.of("", "0", "-1", "1.2,3", "1e-19", "1e20")) {
            assertThrows(IllegalArgumentException.class, () -> TransacoesController.interpretarValor(texto), texto);
        }
    }
}
