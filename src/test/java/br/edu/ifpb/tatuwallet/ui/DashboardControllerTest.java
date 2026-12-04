package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DashboardControllerTest {
    @Test
    void resumeSaldosEmPortuguesSemConfundirSaldoPositivoComZero() {
        assertEquals("0,0000", SaldosUi.resumir(BigDecimal.ZERO));
        assertEquals("< 0,0001", SaldosUi.resumir(new BigDecimal("0.000000000000000001")));
        assertEquals("1.250,1235", SaldosUi.resumir(new BigDecimal("1250.12345")));
    }

    @Test
    void semCarteirasRetornaZeroSemConsultarAnvil() {
        var saldo = DashboardController.consolidar(List.of(), endereco -> fail("Consulta inesperada"));
        assertEquals(0, saldo.carteiras());
        assertEquals(0, saldo.consultadas());
        assertEquals(BigDecimal.ZERO, saldo.total());
    }

    @Test
    void somaOsSaldosComPrecisaoDeWei() {
        var saldo = DashboardController.consolidar(List.of(carteira("a"), carteira("b")),
                endereco -> new BigDecimal(endereco.equals("a") ? "1.000000000000000001" : "2.1"));
        assertEquals(2, saldo.consultadas());
        assertEquals(new BigDecimal("3.100000000000000001"), saldo.total());
    }

    @Test
    void preservaSaldosObtidosQuandoUmaConsultaFalha() {
        var saldo = DashboardController.consolidar(List.of(carteira("a"), carteira("b")), endereco -> {
            if (endereco.equals("a")) throw new IllegalStateException("Resposta inválida");
            return BigDecimal.TEN;
        });
        assertEquals(2, saldo.carteiras());
        assertEquals(1, saldo.consultadas());
        assertEquals(BigDecimal.TEN, saldo.total());
        assertFalse(saldo.anvilIndisponivel());
    }

    @Test
    void identificaAnvilIndisponivelMesmoSemSaldoConsultado() {
        var saldo = DashboardController.consolidar(List.of(carteira("a")), endereco -> {
            throw new AnvilIndisponivelException("Anvil desligado");
        });
        assertEquals(1, saldo.carteiras());
        assertEquals(0, saldo.consultadas());
        assertTrue(saldo.anvilIndisponivel());
    }

    private static Carteira carteira(String endereco) {
        Carteira carteira = new Carteira();
        carteira.setEndereco(endereco);
        return carteira;
    }
}
