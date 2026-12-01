package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MovimentacaoFiatDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final MovimentacaoFiatDAO movDAO = new MovimentacaoFiatDAO();
    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            usuarioDAO.remover(id);
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Fiat " + s, "fiat-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveExecutarCrudCompleto() {
        Usuario u = criarUsuario();
        MovimentacaoFiat mov = movDAO.inserir(new MovimentacaoFiat(null, u, new BigDecimal("500.00"), NaturezaMovimentacao.APORTE, null));

        assertNotNull(mov.getId());
        assertNotNull(mov.getDataHora());
        assertTrue(movDAO.buscarPorId(mov.getId()).isPresent());
        assertTrue(movDAO.listar().stream().anyMatch(x -> x.getId().equals(mov.getId())));

        mov.setValor(new BigDecimal("300.00"));
        mov.setNatureza(NaturezaMovimentacao.RETIRADA);
        movDAO.atualizar(mov);

        MovimentacaoFiat atualizada = movDAO.buscarPorId(mov.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("300.00").compareTo(atualizada.getValor()));
        assertEquals(NaturezaMovimentacao.RETIRADA, atualizada.getNatureza());

        movDAO.remover(mov.getId());
        assertTrue(movDAO.buscarPorId(mov.getId()).isEmpty());
    }

    @Test
    void deveListarFiltradoPorUsuarioNaturezaEPeriodo() {
        Usuario u1 = criarUsuario();
        Usuario u2 = criarUsuario();

        LocalDateTime t1 = LocalDateTime.of(2026, 3, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 3, 2, 10, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 3, 3, 10, 0);

        movDAO.inserir(new MovimentacaoFiat(null, u1, new BigDecimal("100.00"), NaturezaMovimentacao.APORTE, t1));
        movDAO.inserir(new MovimentacaoFiat(null, u1, new BigDecimal("50.00"), NaturezaMovimentacao.RETIRADA, t2));
        movDAO.inserir(new MovimentacaoFiat(null, u1, new BigDecimal("200.00"), NaturezaMovimentacao.APORTE, t3));
        movDAO.inserir(new MovimentacaoFiat(null, u2, new BigDecimal("999.00"), NaturezaMovimentacao.APORTE, t2));

        List<MovimentacaoFiat> aportesU1 = movDAO.listarFiltrado(u1.getId(), NaturezaMovimentacao.APORTE, null, null);
        assertEquals(2, aportesU1.size());
        assertEquals(0, new BigDecimal("100.00").compareTo(aportesU1.get(0).getValor()));
        assertEquals(0, new BigDecimal("200.00").compareTo(aportesU1.get(1).getValor()));

        List<MovimentacaoFiat> periodo = movDAO.listarFiltrado(u1.getId(), null, t1, t2);
        assertEquals(2, periodo.size());
    }
}
