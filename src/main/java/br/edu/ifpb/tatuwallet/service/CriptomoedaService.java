package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;

import java.util.List;
import java.util.Objects;

/**
 * Serviço de apoio para consulta de criptomoedas.
 */
public class CriptomoedaService {

    private final CriptomoedaDAO criptomoedaDAO;

    public CriptomoedaService(CriptomoedaDAO criptomoedaDAO) {
        this.criptomoedaDAO = Objects.requireNonNull(criptomoedaDAO, "criptomoedaDAO é obrigatório.");
    }

    public List<Criptomoeda> listar() {
        return criptomoedaDAO.listar();
    }

    public Criptomoeda buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id da criptomoeda é obrigatório.");
        }
        return criptomoedaDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Criptomoeda não encontrada para o id: " + id));
    }

    public Criptomoeda buscarPorSimbolo(String simbolo) {
        if (simbolo == null || simbolo.isBlank()) {
            throw new ValidacaoException("O símbolo da criptomoeda é obrigatório.");
        }
        return criptomoedaDAO.buscarPorSimbolo(simbolo.trim())
                .orElseThrow(() -> new RegistroNaoEncontradoException("Criptomoeda não encontrada para o símbolo: " + simbolo));
    }
}