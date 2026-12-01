package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FavoritoDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
    private final FavoritoDAO favoritoDAO = new FavoritoDAO();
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
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Fav " + s, "fav-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveExecutarCrudTrocandoCriptomoedaNoAtualizar() {
        Usuario u = criarUsuario();
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        Criptomoeda btc = criptomoedaDAO.buscarPorSimbolo("BTC").orElseThrow();

        Favorito fav = favoritoDAO.inserir(new Favorito(null, u, eth));
        assertNotNull(fav.getId());
        assertTrue(favoritoDAO.buscarPorId(fav.getId()).isPresent());
        assertTrue(favoritoDAO.listar().stream().anyMatch(x -> x.getId().equals(fav.getId())));

        fav.setCriptomoeda(btc);
        favoritoDAO.atualizar(fav);

        Favorito atualizado = favoritoDAO.buscarPorId(fav.getId()).orElseThrow();
        assertEquals(btc.getId(), atualizado.getCriptomoeda().getId());

        favoritoDAO.remover(fav.getId());
        assertTrue(favoritoDAO.buscarPorId(fav.getId()).isEmpty());
    }

    @Test
    void deveListarPorUsuarioComCriptomoedaCompletaEVerificarExistencia() {
        Usuario u = criarUsuario();
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();
        Criptomoeda usdt = criptomoedaDAO.buscarPorSimbolo("USDT").orElseThrow();

        favoritoDAO.inserir(new Favorito(null, u, eth));
        favoritoDAO.inserir(new Favorito(null, u, usdt));

        List<Favorito> lista = favoritoDAO.listarPorUsuario(u.getId());
        assertEquals(2, lista.size());
        assertEquals("ETH", lista.get(0).getCriptomoeda().getSimbolo());
        assertEquals("Ethereum", lista.get(0).getCriptomoeda().getNome());
        assertEquals("USDT", lista.get(1).getCriptomoeda().getSimbolo());

        assertTrue(favoritoDAO.existe(u.getId(), eth.getId()));
        Criptomoeda btc = criptomoedaDAO.buscarPorSimbolo("BTC").orElseThrow();
        assertFalse(favoritoDAO.existe(u.getId(), btc.getId()));
    }

    @Test
    void deveLancarRegistroDuplicadoAoFavoritarMesmaCriptomoedaDuasVezes() {
        Usuario u = criarUsuario();
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("ETH").orElseThrow();

        favoritoDAO.inserir(new Favorito(null, u, eth));
        Favorito duplicado = new Favorito(null, u, eth);

        assertThrows(RegistroDuplicadoException.class, () -> favoritoDAO.inserir(duplicado));
    }
}
