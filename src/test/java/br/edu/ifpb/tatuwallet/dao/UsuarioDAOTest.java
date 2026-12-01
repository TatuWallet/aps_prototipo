package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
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
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final MovimentacaoFiatDAO movimentacaoDAO = new MovimentacaoFiatDAO();
    private final FavoritoDAO favoritoDAO = new FavoritoDAO();
    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();

    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            usuarioDAO.remover(id);
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario(String prefixo) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Usuário " + prefixo, prefixo + "-" + sufixo + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveExecutarCrudCompleto() {
        Usuario criado = criarUsuario("crud");
        assertNotNull(criado.getId());

        Optional<Usuario> encontrado = usuarioDAO.buscarPorId(criado.getId());
        assertTrue(encontrado.isPresent());
        assertEquals(criado.getEmail(), encontrado.get().getEmail());

        assertTrue(usuarioDAO.listar().stream().anyMatch(u -> u.getId().equals(criado.getId())));

        criado.setNome("Nome Atualizado");
        criado.setEmail("atualizado-" + criado.getId() + "@tatu.edu.br");
        usuarioDAO.atualizar(criado);

        Usuario atualizado = usuarioDAO.buscarPorId(criado.getId()).orElseThrow();
        assertEquals("Nome Atualizado", atualizado.getNome());
        assertEquals(criado.getEmail(), atualizado.getEmail());

        usuarioDAO.remover(criado.getId());
        assertTrue(usuarioDAO.buscarPorId(criado.getId()).isEmpty());
    }

    @Test
    void deveConsultarPorEmailEValidarDuplicidadeNaEdicao() {
        Usuario u1 = criarUsuario("u1");
        Usuario u2 = criarUsuario("u2");

        assertTrue(usuarioDAO.buscarPorEmail(u1.getEmail()).isPresent());
        assertTrue(usuarioDAO.existePorEmail(u1.getEmail()));
        assertFalse(usuarioDAO.existePorEmail("inexistente-" + UUID.randomUUID() + "@tatu.edu.br"));

        assertFalse(usuarioDAO.existeOutroComEmail(u1.getEmail(), u1.getId()));
        assertTrue(usuarioDAO.existeOutroComEmail(u1.getEmail(), u2.getId()));
    }

    @Test
    void deveLancarRegistroDuplicadoAoInserirEmailRepetido() {
        Usuario u1 = criarUsuario("dup");
        Usuario duplicado = new Usuario(null, "Outro Nome", u1.getEmail());

        assertThrows(RegistroDuplicadoException.class, () -> usuarioDAO.inserir(duplicado));
    }

    @Test
    void deveRemoverEmCascataRegistrosVinculadosAoUsuario() {
        Usuario u = criarUsuario("cascade");
        Carteira carteira = carteiraDAO.inserir(
                new Carteira(null, "0x1111111111111111111111111111111111111111", TipoCarteira.CRIADA, "Principal", u)
        );
        MovimentacaoFiat mov = movimentacaoDAO.inserir(
                new MovimentacaoFiat(null, u, new BigDecimal("250.00"), NaturezaMovimentacao.APORTE, null)
        );
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        Favorito fav = favoritoDAO.inserir(new Favorito(null, u, eth));

        usuarioDAO.remover(u.getId());

        assertTrue(usuarioDAO.buscarPorId(u.getId()).isEmpty());
        assertTrue(carteiraDAO.buscarPorId(carteira.getId()).isEmpty());
        assertTrue(movimentacaoDAO.buscarPorId(mov.getId()).isEmpty());
        assertTrue(favoritoDAO.buscarPorId(fav.getId()).isEmpty());
    }
}
