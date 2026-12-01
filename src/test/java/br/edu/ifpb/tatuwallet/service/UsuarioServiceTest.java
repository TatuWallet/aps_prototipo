package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioServiceTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final FavoritoDAO favoritoDAO = new FavoritoDAO();
    private final MovimentacaoFiatDAO movimentacaoDAO = new MovimentacaoFiatDAO();
    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();

    private final UsuarioService service = new UsuarioService(usuarioDAO, carteiraDAO, favoritoDAO, movimentacaoDAO);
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

    private Usuario criarUsuario(String prefixo) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = service.inserir("Nome " + prefixo, prefixo + "-" + s + "@tatu.edu.br");
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveRejeitarEmailInvalidoENomeVazio() {
        assertThrows(ValidacaoException.class, () -> service.inserir("Ana", "email-invalido"));
        assertThrows(ValidacaoException.class, () -> service.inserir("Ana", ""));
        assertThrows(ValidacaoException.class, () -> service.inserir("   ", "ana@tatu.edu.br"));
        assertThrows(ValidacaoException.class, () -> service.inserir(null, "ana@tatu.edu.br"));
    }

    @Test
    void deveRejeitarEmailDuplicadoAoInserir() {
        Usuario u = criarUsuario("dup");
        assertThrows(RegistroDuplicadoException.class, () -> service.inserir("Outro", u.getEmail().toUpperCase()));
    }

    @Test
    void deveRejeitarEmailDeOutroUsuarioAoAlterarEPermitirProprioEmail() {
        Usuario u1 = criarUsuario("u1");
        Usuario u2 = criarUsuario("u2");

        assertThrows(RegistroDuplicadoException.class, () -> service.alterar(u1.getId(), "Novo Nome", u2.getEmail()));

        Usuario alterado = service.alterar(u1.getId(), "Nome Atualizado", u1.getEmail());
        assertEquals("Nome Atualizado", alterado.getNome());
        assertEquals(u1.getEmail(), alterado.getEmail());
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoBuscarInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.buscarPorId(999999999L));
    }

    @Test
    void deveRetornarContagensCorretasDeVinculos() {
        Usuario u = criarUsuario("vinculos");
        carteiraDAO.inserir(new Carteira(null, "0x1111111111111111111111111111111111111111", TipoCarteira.CRIADA, "C1", u));
        carteiraDAO.inserir(new Carteira(null, "0x2222222222222222222222222222222222222222", TipoCarteira.IMPORTADA, "C2", u));

        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        favoritoDAO.inserir(new Favorito(null, u, eth));

        movimentacaoDAO.inserir(new MovimentacaoFiat(null, u, new BigDecimal("100.00"), NaturezaMovimentacao.APORTE, null));
        movimentacaoDAO.inserir(new MovimentacaoFiat(null, u, new BigDecimal("50.00"), NaturezaMovimentacao.RETIRADA, null));
        movimentacaoDAO.inserir(new MovimentacaoFiat(null, u, new BigDecimal("25.00"), NaturezaMovimentacao.APORTE, null));

        VinculosUsuario vinculos = service.vinculos(u.getId());
        assertEquals(2L, vinculos.carteiras());
        assertEquals(1L, vinculos.favoritos());
        assertEquals(3L, vinculos.movimentacoes());

        service.remover(u.getId());
        assertThrows(RegistroNaoEncontradoException.class, () -> service.buscarPorId(u.getId()));
    }
}
