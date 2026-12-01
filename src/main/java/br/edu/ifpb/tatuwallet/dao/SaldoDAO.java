package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Saldo;

import java.util.List;
import java.util.Optional;

public class SaldoDAO implements Dao<Saldo> {

    @Override
    public void inserir(Saldo entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Saldo> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Saldo> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Saldo entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
