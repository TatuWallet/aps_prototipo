package br.edu.ifpb.tatuwallet.dao;

import java.util.List;
import java.util.Optional;

/**
 * Contrato genérico de persistência para entidades do domínio.
 *
 * @param <T> tipo da entidade gerenciada
 */
public interface Dao<T> {

    T inserir(T obj);

    List<T> listar();

    Optional<T> buscarPorId(Long id);

    void atualizar(T obj);

    void remover(Long id);
}
