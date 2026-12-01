package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;

import java.util.List;
import java.util.Optional;

public class CriptomoedaDAO implements Dao<Criptomoeda> {

    @Override
    public void inserir(Criptomoeda entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Criptomoeda> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Criptomoeda> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Criptomoeda entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
