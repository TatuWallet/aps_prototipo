package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Usuario;

import java.util.List;
import java.util.Optional;

public class UsuarioDAO implements Dao<Usuario> {

    @Override
    public void inserir(Usuario entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public List<Usuario> listar() {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public Optional<Usuario> buscarPorId(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void atualizar(Usuario entidade) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }

    @Override
    public void remover(Long id) {
        throw new UnsupportedOperationException("Método ainda não implementado.");
    }
}
