package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.PrecoHistoricoDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CotacaoServiceTest {

    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
    private final PrecoHistoricoDAO precoHistoricoDAO = new PrecoHistoricoDAO();
    private final CotacaoService service = new CotacaoService(precoHistoricoDAO, criptomoedaDAO);

    private final List<Long> criptosCriadas = new ArrayList<>();
    private final List<Long> precosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : precosCriados) {
            precoHistoricoDAO.remover(id);
        }
        precosCriados.clear();
        for (Long id : criptosCriadas) {
            if (criptomoedaDAO.buscarPorId(id).isPresent()) {
                criptomoedaDAO.remover(id);
            }
        }
        criptosCriadas.clear();
    }

    private Criptomoeda criarCriptomoeda() {
        String s = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        Criptomoeda c = criptomoedaDAO.inserir(new Criptomoeda(null, "Q" + s, "Cotacao " + s));
        criptosCriadas.add(c.getId());
        return c;
    }

    private PrecoHistorico inserirPreco(Criptomoeda c, String valor, LocalDateTime dataHora) {
        PrecoHistorico p = service.inserir(c.getId(), new BigDecimal(valor), dataHora);
        precosCriados.add(p.getId());
        return p;
    }

    @Test
    void deveRejeitarCotacaoParaCriptomoedaInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.inserir(
                999999999L, new BigDecimal("100.00"), LocalDateTime.now()));
    }

    @Test
    void deveRejeitarPrecoNegativoAoInserir() {
        Criptomoeda c = criarCriptomoeda();
        assertThrows(ValidacaoException.class, () -> service.inserir(
                c.getId(), new BigDecimal("-0.01"), LocalDateTime.now()));
    }

    @Test
    void deveListarHistoricoEmOrdemCronologica() {
        Criptomoeda c = criarCriptomoeda();
        LocalDateTime t1 = LocalDateTime.of(2026, 1, 10, 8, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 1, 11, 8, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 1, 12, 8, 0);

        inserirPreco(c, "300.00", t3);
        inserirPreco(c, "100.00", t1);
        inserirPreco(c, "200.00", t2);

        List<PrecoHistorico> historico = service.listarHistorico(c.getId(), null, null);
        assertEquals(3, historico.size());
        assertEquals(0, new BigDecimal("100.00").compareTo(historico.get(0).getPreco()));
        assertEquals(0, new BigDecimal("200.00").compareTo(historico.get(1).getPreco()));
        assertEquals(0, new BigDecimal("300.00").compareTo(historico.get(2).getPreco()));
        assertEquals(c.getSimbolo(), historico.get(0).getCriptomoeda().getSimbolo());

        List<PrecoHistorico> filtrado = service.listarHistorico(c.getId(), t1, t2);
        assertEquals(2, filtrado.size());
    }

    @Test
    void ultimaCotacaoDeveDevolverAMaisRecente() {
        Criptomoeda c = criarCriptomoeda();
        inserirPreco(c, "150.00", LocalDateTime.of(2026, 1, 20, 10, 0));
        inserirPreco(c, "250.00", LocalDateTime.of(2026, 1, 22, 10, 0));
        inserirPreco(c, "200.00", LocalDateTime.of(2026, 1, 21, 10, 0));

        Optional<PrecoHistorico> ultima = service.ultimaCotacao(c.getId());
        assertTrue(ultima.isPresent());
        assertEquals(0, new BigDecimal("250.00").compareTo(ultima.get().getPreco()));
        assertEquals(LocalDateTime.of(2026, 1, 22, 10, 0), ultima.get().getDataHora());

        Criptomoeda semCotacao = criarCriptomoeda();
        assertTrue(service.ultimaCotacao(semCotacao.getId()).isEmpty());
    }

    @Test
    void alterarDeveRejeitarPrecoNegativoEPermitirPrecoValido() {
        Criptomoeda c = criarCriptomoeda();
        PrecoHistorico p = inserirPreco(c, "100.00", LocalDateTime.of(2026, 1, 25, 9, 0));

        assertThrows(ValidacaoException.class, () -> service.alterar(p.getId(), new BigDecimal("-1.00"), null));

        PrecoHistorico alterado = service.alterar(p.getId(), new BigDecimal("175.50"), null);
        assertEquals(0, new BigDecimal("175.50").compareTo(alterado.getPreco()));

        PrecoHistorico doBanco = precoHistoricoDAO.buscarPorId(p.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("175.50").compareTo(doBanco.getPreco()));
    }
}