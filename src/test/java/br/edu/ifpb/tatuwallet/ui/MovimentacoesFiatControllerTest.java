package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao.APORTE;
import static br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao.RETIRADA;
import static org.junit.jupiter.api.Assertions.*;

class MovimentacoesFiatControllerTest {
    @Test
    void aceitaValorBrasileiroExatoNoLimiteDoSchema() {
        var maximo = new BigDecimal("999999999999999999.99");
        assertEquals(maximo, MovimentacoesFiatController.lerValor("999.999.999.999.999.999,99"));
        assertEquals(new BigDecimal("1250.50"), MovimentacoesFiatController.lerValor("1250.50"));
        assertEquals("R$ 1.250,50", MovimentacoesFiatController.reais(new BigDecimal("1250.50")).replace('\u00a0', ' '));
    }

    @Test
    void rejeitaValoresQueNaoPodemSerPersistidosExatamente() {
        for (String texto : List.of("", "0", "-5", "1,002", "1,23,45", "1e2", "1000000000000000000")) {
            assertThrows(IllegalArgumentException.class, () -> MovimentacoesFiatController.lerValor(texto), texto);
        }
    }

    @Test
    void validaDataHoraEIntervalo() {
        assertEquals(LocalDateTime.of(2024, 2, 29, 0, 0),
                MovimentacoesFiatController.lerDataHora("29/02/2024", "00:00"));
        assertEquals(LocalDateTime.of(2024, 2, 29, 23, 59, 59),
                MovimentacoesFiatController.lerDataHora("29/02/2024", "23:59:59"));
        assertEquals(LocalDateTime.of(2024, 2, 29, 23, 59),
                MovimentacoesFiatController.lerDataHora("29/02/2024", "23:59"));
        assertThrows(IllegalArgumentException.class, () -> MovimentacoesFiatController.lerDataHora("29/02/2025", "12:30"));
        assertThrows(IllegalArgumentException.class, () -> MovimentacoesFiatController.lerDataHora("28/02/2025", "24:00"));
        var dia = LocalDate.of(2025, 2, 28);
        assertThrows(IllegalArgumentException.class,
                () -> new MovimentacoesFiatController.Filtros(null, dia, dia.minusDays(1)));
    }

    @Test
    void incluiOsLimitesEFiltraTipoApenasNoHistorico() {
        LocalDate dia = LocalDate.of(2025, 2, 28);
        var aporte = movimento("0.01", APORTE, dia.atStartOfDay());
        var retirada = movimento("0.03", RETIRADA, dia.plusDays(1).atStartOfDay().minusNanos(1000));
        var fora = movimento("99.00", RETIRADA, dia.plusDays(1).atStartOfDay());
        var resultado = MovimentacoesFiatController.resumir(List.of(fora, retirada, aporte),
                new MovimentacoesFiatController.Filtros(RETIRADA, dia, dia));
        assertEquals(new BigDecimal("0.01"), resultado.aportes());
        assertEquals(new BigDecimal("0.03"), resultado.retiradas());
        assertEquals(new BigDecimal("-0.02"), resultado.aportes().subtract(resultado.retiradas()));
        assertEquals(List.of(retirada), resultado.historico());
    }

    private static MovimentacaoFiat movimento(String valor, NaturezaMovimentacao tipo, LocalDateTime data) {
        return new MovimentacaoFiat(null, null, new BigDecimal(valor), tipo, data);
    }
}
