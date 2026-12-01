package br.edu.ifpb.tatuwallet.service;

/**
 * Contagem de registros vinculados a um usuário para aviso antes da exclusão em cascata.
 */
public record VinculosUsuario(long carteiras, long favoritos, long movimentacoes) {
}
