package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;

import java.util.List;
import java.util.Optional;

public class MovimentacaoFiatDAO implements Dao<MovimentacaoFiat> {

    @Override
    public void inserir(MovimentacaoFiat entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<MovimentacaoFiat> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<MovimentacaoFiat> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(MovimentacaoFiat entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
