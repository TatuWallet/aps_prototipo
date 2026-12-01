package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;

import java.util.Optional;

/**
 * DTO de leitura que combina um favorito com a cotação atual da criptomoeda, quando disponível.
 */
public record FavoritoComCotacao(Favorito favorito, Optional<PrecoHistorico> cotacaoAtual) {
}