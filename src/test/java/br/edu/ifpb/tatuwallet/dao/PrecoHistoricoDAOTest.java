package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PrecoHistoricoDAOTest {

    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
    private final PrecoHistoricoDAO precoDAO = new PrecoHistoricoDAO();
    private final List<Long> precosCriados = new ArrayList<>();
    private Criptomoeda moedaCriada;

    @AfterEach
    void limpar() {
        for (Long id : precosCriados) {
            precoDAO.remover(id);
        }
        precosCriados.clear();
        if (moedaCriada != null) criptomoedaDAO.remover(moedaCriada.getId());
    }

    private PrecoHistorico inserirPreco(Criptomoeda c, BigDecimal valor, LocalDateTime dataHora) {
        PrecoHistorico p = precoDAO.inserir(new PrecoHistorico(null, c, valor, dataHora));
        precosCriados.add(p.getId());
        return p;
    }

    @Test
    void selecionaUltimaCotacaoPorDataEDesempataPeloId() {
        String codigo = java.util.UUID.randomUUID().toString().substring(0, 16);
        moedaCriada = criptomoedaDAO.inserir(new Criptomoeda(null, codigo, "Moeda de teste"));
        LocalDateTime data = LocalDateTime.of(2026, 3, 1, 10, 0);
        inserirPreco(moedaCriada, BigDecimal.ONE, data);
        PrecoHistorico ultima = inserirPreco(moedaCriada, BigDecimal.TEN, data);
        inserirPreco(moedaCriada, BigDecimal.ZERO, data.minusDays(1));

        assertEquals(List.of(ultima.getId()), precoDAO.listarUltimasPorCriptomoeda().stream()
                .filter(cotacao -> cotacao.getCriptomoeda().equals(moedaCriada))
                .map(PrecoHistorico::getId).toList());
    }

    @Test
    void deveExecutarCrudCompleto() {
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        PrecoHistorico p = inserirPreco(eth, new BigDecimal("15000.12345678"), null);

        assertNotNull(p.getId());
        assertNotNull(p.getDataHora());
        assertTrue(precoDAO.buscarPorId(p.getId()).isPresent());
        assertTrue(precoDAO.listar().stream().anyMatch(x -> x.getId().equals(p.getId())));

        p.setPreco(new BigDecimal("16000.00000000"));
        precoDAO.atualizar(p);

        PrecoHistorico atualizado = precoDAO.buscarPorId(p.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("16000.00000000").compareTo(atualizado.getPreco()));

        precoDAO.remover(p.getId());
        assertTrue(precoDAO.buscarPorId(p.getId()).isEmpty());
    }

    @Test
    void deveListarMultiplasCotacoesFiltradasComCriptomoedaCompleta() {
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        Criptomoeda btc = criptomoedaDAO.buscarPorSimbolo("BTC").orElseThrow();

        LocalDateTime t1 = LocalDateTime.of(2026, 2, 1, 9, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 2, 2, 9, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 2, 3, 9, 0);

        inserirPreco(eth, new BigDecimal("12000.00"), t3);
        inserirPreco(eth, new BigDecimal("10000.00"), t1);
        inserirPreco(btc, new BigDecimal("500000.00"), t2);

        List<PrecoHistorico> listaEth = precoDAO.listarFiltrado(eth.getId(), t1, t3);
        assertEquals(2, listaEth.size());
        assertEquals(0, new BigDecimal("10000.00").compareTo(listaEth.get(0).getPreco()));
        assertEquals(0, new BigDecimal("12000.00").compareTo(listaEth.get(1).getPreco()));
        assertEquals("ETH", listaEth.get(0).getCriptomoeda().getSimbolo());
        assertEquals("Ethereum", listaEth.get(0).getCriptomoeda().getNome());

        List<PrecoHistorico> janelaGeral = precoDAO.listarFiltrado(null, t1, t2);
        assertEquals(2, janelaGeral.size());
        assertEquals("ETH", janelaGeral.get(0).getCriptomoeda().getSimbolo());
        assertEquals("BTC", janelaGeral.get(1).getCriptomoeda().getSimbolo());
    }
}
