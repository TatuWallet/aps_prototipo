package br.edu.ifpb.tatuwallet.service;

/**
 * Contagem de registros vinculados a uma carteira para aviso antes da exclusão em cascata.
 */
public record VinculosCarteira(long snapshots, long transacoes) {
}
