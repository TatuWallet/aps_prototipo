package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Serviço de casos de uso relacionados a favoritos (UC-25 a UC-28).
 */
public class FavoritoService {

    private final FavoritoDAO favoritoDAO;
    private final UsuarioDAO usuarioDAO;
    private final CriptomoedaDAO criptomoedaDAO;
    private final CotacaoService cotacaoService;

    public FavoritoService(FavoritoDAO favoritoDAO,
                           UsuarioDAO usuarioDAO,
                           CriptomoedaDAO criptomoedaDAO,
                           CotacaoService cotacaoService) {
        this.favoritoDAO = Objects.requireNonNull(favoritoDAO, "favoritoDAO é obrigatório.");
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO é obrigatório.");
        this.criptomoedaDAO = Objects.requireNonNull(criptomoedaDAO, "criptomoedaDAO é obrigatório.");
        this.cotacaoService = Objects.requireNonNull(cotacaoService, "cotacaoService é obrigatório.");
    }

    public Favorito inserir(Long usuarioId, Long criptomoedaId) {
        Usuario usuario = buscarUsuario(usuarioId);
        Criptomoeda criptomoeda = buscarCriptomoeda(criptomoedaId);
        if (favoritoDAO.existe(usuarioId, criptomoedaId)) {
            throw new RegistroDuplicadoException("O usuário já possui esta criptomoeda como favorita: " + criptomoedaId);
        }
        return favoritoDAO.inserir(new Favorito(null, usuario, criptomoeda));
    }

    public List<FavoritoComCotacao> listarPorUsuario(Long usuarioId) {
        List<FavoritoComCotacao> resultado = new ArrayList<>();
        for (Favorito favorito : listarRegistrosPorUsuario(usuarioId)) {
            Long criptoId = favorito.getCriptomoeda().getId();
            resultado.add(new FavoritoComCotacao(favorito, cotacaoService.ultimaCotacao(criptoId)));
        }
        return resultado;
    }

    public List<Favorito> listarRegistrosPorUsuario(Long usuarioId) {
        buscarUsuario(usuarioId);
        return favoritoDAO.listarPorUsuario(usuarioId);
    }

    public Favorito alterar(Long id, Long novaCriptomoedaId) {
        Favorito existente = buscarPorId(id);
        Criptomoeda novaCriptomoeda = buscarCriptomoeda(novaCriptomoedaId);
        Long usuarioId = existente.getUsuario().getId();
        Long criptoAtualId = existente.getCriptomoeda().getId();
        if (!Objects.equals(criptoAtualId, novaCriptomoedaId) && favoritoDAO.existe(usuarioId, novaCriptomoedaId)) {
            throw new RegistroDuplicadoException("O usuário já possui esta criptomoeda como favorita: " + novaCriptomoedaId);
        }
        existente.setCriptomoeda(novaCriptomoeda);
        favoritoDAO.atualizar(existente);
        return existente;
    }

    public void remover(Long id) {
        buscarPorId(id);
        favoritoDAO.remover(id);
    }

    private Favorito buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id do favorito é obrigatório.");
        }
        return favoritoDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Favorito não encontrado para o id: " + id));
    }

    private Usuario buscarUsuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        return usuarioDAO.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + usuarioId));
    }

    private Criptomoeda buscarCriptomoeda(Long criptomoedaId) {
        if (criptomoedaId == null) {
            throw new ValidacaoException("O id da criptomoeda é obrigatório.");
        }
        return criptomoedaDAO.buscarPorId(criptomoedaId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Criptomoeda não encontrada para o id: " + criptomoedaId));
    }
}
