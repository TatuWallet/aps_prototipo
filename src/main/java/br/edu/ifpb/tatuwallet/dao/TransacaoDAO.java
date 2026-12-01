package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Transacao;

import java.util.List;
import java.util.Optional;

public class TransacaoDAO implements Dao<Transacao> {

    @Override
    public void inserir(Transacao entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Transacao> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Transacao> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Transacao entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
