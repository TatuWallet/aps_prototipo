package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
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

class MovimentacaoFiatServiceTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final MovimentacaoFiatDAO movimentacaoFiatDAO = new MovimentacaoFiatDAO();
    private final MovimentacaoFiatService service = new MovimentacaoFiatService(movimentacaoFiatDAO, usuarioDAO);

    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Fiat " + s, "mov-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveRejeitarValorZeroNegativoENulo() {
        Usuario u = criarUsuario();

        assertThrows(ValidacaoException.class, () -> service.inserir(
                u.getId(), BigDecimal.ZERO, NaturezaMovimentacao.APORTE));
        assertThrows(ValidacaoException.class, () -> service.inserir(
                u.getId(), new BigDecimal("-10.00"), NaturezaMovimentacao.APORTE));
        assertThrows(ValidacaoException.class, () -> service.inserir(
                u.getId(), null, NaturezaMovimentacao.APORTE));
        assertThrows(ValidacaoException.class, () -> service.inserir(
                u.getId(), new BigDecimal("10.00"), null));
    }

    @Test
    void deveRejeitarUsuarioInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.inserir(
                999999999L, new BigDecimal("100.00"), NaturezaMovimentacao.APORTE));
    }

    @Test
    void deveFiltrarPorNatureza() {
        Usuario u = criarUsuario();
        service.inserir(u.getId(), new BigDecimal("500.00"), NaturezaMovimentacao.APORTE);
        service.inserir(u.getId(), new BigDecimal("200.00"), NaturezaMovimentacao.RETIRADA);
        service.inserir(u.getId(), new BigDecimal("150.00"), NaturezaMovimentacao.APORTE);

        List<MovimentacaoFiat> aportes = service.listar(u.getId(), NaturezaMovimentacao.APORTE, null, null);
        assertEquals(2, aportes.size());
        assertTrue(aportes.stream().allMatch(m -> m.getNatureza() == NaturezaMovimentacao.APORTE));

        List<MovimentacaoFiat> retiradas = service.listar(u.getId(), NaturezaMovimentacao.RETIRADA, null, null);
        assertEquals(1, retiradas.size());
        assertEquals(0, new BigDecimal("200.00").compareTo(retiradas.get(0).getValor()));

        assertEquals(3, service.listar(u.getId(), null, null, null).size());
    }

    @Test
    void alterarDeveRejeitarValorInvalidoEPermitirValorValido() {
        Usuario u = criarUsuario();
        MovimentacaoFiat mov = service.inserir(u.getId(), new BigDecimal("100.00"), NaturezaMovimentacao.APORTE);

        assertThrows(ValidacaoException.class, () -> service.alterar(
                mov.getId(), BigDecimal.ZERO, NaturezaMovimentacao.APORTE));
        assertThrows(ValidacaoException.class, () -> service.alterar(
                mov.getId(), new BigDecimal("-5.00"), NaturezaMovimentacao.APORTE));
        assertThrows(ValidacaoException.class, () -> service.alterar(
                mov.getId(), null, NaturezaMovimentacao.APORTE));

        MovimentacaoFiat alterada = service.alterar(
                mov.getId(), new BigDecimal("80.50"), NaturezaMovimentacao.RETIRADA);
        assertEquals(0, new BigDecimal("80.50").compareTo(alterada.getValor()));
        assertEquals(NaturezaMovimentacao.RETIRADA, alterada.getNatureza());

        MovimentacaoFiat doBanco = movimentacaoFiatDAO.buscarPorId(mov.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("80.50").compareTo(doBanco.getValor()));
        assertEquals(NaturezaMovimentacao.RETIRADA, doBanco.getNatureza());
    }

    @Test
    void persisteDataInformadaEPreservaDataEPerfilNaEdicao() {
        Usuario perfil = criarUsuario();
        Usuario outroPerfil = criarUsuario();
        var dataHora = LocalDateTime.of(2025, 3, 4, 17, 35);
        var valor = new BigDecimal("999999999999999999.99");
        var registro = service.inserir(perfil.getId(), valor, NaturezaMovimentacao.RETIRADA, dataHora);
        assertEquals(dataHora, registro.getDataHora());
        assertEquals(valor, service.listar(perfil.getId(), null, dataHora, dataHora).get(0).getValor());
        assertTrue(service.listar(outroPerfil.getId(), null, dataHora, dataHora).isEmpty());

        service.alterar(registro.getId(), new BigDecimal("123.45"), NaturezaMovimentacao.APORTE);
        var atualizado = movimentacaoFiatDAO.buscarPorId(registro.getId()).orElseThrow();
        assertEquals(perfil.getId(), atualizado.getUsuario().getId());
        assertEquals(dataHora, atualizado.getDataHora());
    }

    @Test
    void deveRejeitarAlteracaoDeMovimentacaoInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.alterar(
                999999999L, new BigDecimal("10.00"), NaturezaMovimentacao.APORTE));
    }
}
