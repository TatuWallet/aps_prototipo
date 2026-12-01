package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Favorito;

import java.util.List;
import java.util.Optional;

public class FavoritoDAO implements Dao<Favorito> {

    @Override
    public void inserir(Favorito entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Favorito> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Favorito> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Favorito entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
