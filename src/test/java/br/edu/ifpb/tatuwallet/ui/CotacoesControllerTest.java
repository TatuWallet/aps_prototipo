package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class CotacoesControllerTest {
    @Test
    void cruzaBuscaPorNomeOuSimboloComFavoritos() {
        Criptomoeda cripto = new Criptomoeda(1L, "SOL", "Solana");
        var favorita = new MoedasUi.Moeda(cripto, null, 2L);
        var comum = new MoedasUi.Moeda(cripto, null, null);
        assertTrue(CotacoesController.corresponde(favorita, "  sOL  ", true));
        assertTrue(CotacoesController.corresponde(comum, "LANA", false));
        assertTrue(CotacoesController.corresponde(comum, "", false));
        assertFalse(CotacoesController.corresponde(comum, "SOL", true));
        assertFalse(CotacoesController.corresponde(favorita, "BTC", true));
    }

    @Test
    void leEExibeValorExatoDentroDaPrecisaoDoPostgresql() {
        BigDecimal valor = CotacaoDialog.lerPreco("999999999999,12345678");
        assertEquals(new BigDecimal("999999999999.12345678"), valor);
        assertTrue(MoedasUi.reais(valor).endsWith("999.999.999.999,12345678"));
        assertEquals(BigDecimal.ZERO, CotacaoDialog.lerPreco("0"));
        assertThrows(IllegalArgumentException.class, () -> CotacaoDialog.lerPreco("-0,01"));
        assertThrows(IllegalArgumentException.class, () -> CotacaoDialog.lerPreco("0,000000001"));
        assertThrows(IllegalArgumentException.class, () -> CotacaoDialog.lerPreco("1000000000000"));
        assertThrows(IllegalArgumentException.class, () -> CotacaoDialog.lerPreco("12,34,56"));
    }

    @Test
    void preservaSegundosEMicrossegundosAoEditarHorario() {
        LocalDate dia = LocalDate.of(2026, 12, 4);
        assertEquals(LocalDateTime.of(2026, 12, 4, 9, 10), CotacaoDialog.lerDataHora(dia, "09:10"));
        LocalDateTime horario = dia.atTime(9, 10, 11, 123_456_000);
        assertEquals(horario, CotacaoDialog.lerDataHora(dia, horario.toLocalTime().toString()));
        assertTrue(GraficoCotacoes.dataHora(horario).endsWith("09:10:11.123456"));
        assertThrows(IllegalArgumentException.class, () -> CotacaoDialog.lerDataHora(dia, "24:00"));
    }
}
