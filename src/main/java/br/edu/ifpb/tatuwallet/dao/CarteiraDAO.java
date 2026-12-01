package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Carteira;

import java.util.List;
import java.util.Optional;

public class CarteiraDAO implements Dao<Carteira> {

    @Override
    public void inserir(Carteira entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Carteira> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Carteira> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Carteira entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
