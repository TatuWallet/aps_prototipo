package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.PrecoHistoricoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FavoritoServiceTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
    private final FavoritoDAO favoritoDAO = new FavoritoDAO();
    private final PrecoHistoricoDAO precoHistoricoDAO = new PrecoHistoricoDAO();

    private final CotacaoService cotacaoService = new CotacaoService(precoHistoricoDAO, criptomoedaDAO);
    private final FavoritoService service = new FavoritoService(favoritoDAO, usuarioDAO, criptomoedaDAO, cotacaoService);

    private final List<Long> usuariosCriados = new ArrayList<>();
    private final List<Long> precosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : precosCriados) {
            precoHistoricoDAO.remover(id);
        }
        precosCriados.clear();
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Fav " + s, "fav-svc-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    private Criptomoeda cripto(String simbolo) {
        return criptomoedaDAO.buscarPorSimbolo(simbolo).orElseThrow();
    }

    private void inserirCotacao(Criptomoeda c, String valor, LocalDateTime dataHora) {
        PrecoHistorico p = precoHistoricoDAO.inserir(new PrecoHistorico(null, c, new BigDecimal(valor), dataHora));
        precosCriados.add(p.getId());
    }

    @Test
    void deveRejeitarDuplicadoAoInserir() {
        Usuario u = criarUsuario();
        Criptomoeda eth = cripto("ETH");

        service.inserir(u.getId(), eth.getId());
        assertThrows(RegistroDuplicadoException.class, () -> service.inserir(u.getId(), eth.getId()));
        assertThrows(RegistroNaoEncontradoException.class, () -> service.inserir(u.getId(), 999999999L));
    }

    @Test
    void alterarDeveRejeitarCriptomoedaJaFavorita() {
        Usuario u = criarUsuario();
        Criptomoeda eth = cripto("ETH");
        Criptomoeda btc = cripto("BTC");

        Favorito fav = service.inserir(u.getId(), eth.getId());
        service.inserir(u.getId(), btc.getId());

        assertThrows(RegistroDuplicadoException.class, () -> service.alterar(fav.getId(), btc.getId()));

        Favorito alterado = service.alterar(fav.getId(), eth.getId());
        assertEquals(eth.getId(), alterado.getCriptomoeda().getId());
    }

    @Test
    void listarPorUsuarioDeveRetornarCotacaoQuandoDisponivel() {
        Usuario u = criarUsuario();
        Criptomoeda eth = cripto("ETH");
        Criptomoeda btc = cripto("BTC");

        inserirCotacao(eth, "15000.00", LocalDateTime.of(2026, 4, 1, 10, 0));

        service.inserir(u.getId(), eth.getId());
        service.inserir(u.getId(), btc.getId());

        List<FavoritoComCotacao> lista = service.listarPorUsuario(u.getId());
        assertEquals(2, lista.size());

        FavoritoComCotacao comCotacao = lista.get(0);
        assertEquals(eth.getId(), comCotacao.favorito().getCriptomoeda().getId());
        assertTrue(comCotacao.cotacaoAtual().isPresent());
        assertEquals(0, new BigDecimal("15000.00").compareTo(comCotacao.cotacaoAtual().get().getPreco()));

        FavoritoComCotacao semCotacao = lista.get(1);
        assertEquals(btc.getId(), semCotacao.favorito().getCriptomoeda().getId());
        assertTrue(semCotacao.cotacaoAtual().isEmpty());
    }

    @Test
    void deveRejeitarRemocaoDeFavoritoInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.remover(999999999L));
    }
}