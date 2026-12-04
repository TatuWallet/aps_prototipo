package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Serviço de consulta e manutenção do catálogo de criptomoedas.
 */
public class CriptomoedaService {

    private final CriptomoedaDAO criptomoedaDAO;

    public CriptomoedaService(CriptomoedaDAO criptomoedaDAO) {
        this.criptomoedaDAO = Objects.requireNonNull(criptomoedaDAO, "criptomoedaDAO é obrigatório.");
    }

    public List<Criptomoeda> listar() {
        return criptomoedaDAO.listar();
    }

    public Criptomoeda cadastrar(String simbolo, String nome) {
        return criptomoedaDAO.inserir(validar(null, simbolo, nome));
    }

    public Criptomoeda alterar(Long id, String simbolo, String nome) {
        buscarPorId(id);
        Criptomoeda moeda = validar(id, simbolo, nome);
        criptomoedaDAO.atualizar(moeda);
        return moeda;
    }

    public void remover(Long id) {
        buscarPorId(id);
        criptomoedaDAO.remover(id);
    }

    private Criptomoeda validar(Long id, String simbolo, String nome) {
        String codigo = simbolo == null ? "" : simbolo.strip().toUpperCase(Locale.ROOT);
        String descricao = nome == null ? "" : nome.strip();
        if (codigo.isEmpty() || codigo.codePointCount(0, codigo.length()) > 20) {
            throw new ValidacaoException("Informe um símbolo com até 20 caracteres.");
        }
        if (descricao.isEmpty() || descricao.codePointCount(0, descricao.length()) > 100) {
            throw new ValidacaoException("Informe um nome com até 100 caracteres.");
        }
        if (criptomoedaDAO.buscarPorSimbolo(codigo).filter(moeda -> !Objects.equals(moeda.getId(), id)).isPresent()) {
            throw new RegistroDuplicadoException("Símbolo já cadastrado.");
        }
        return new Criptomoeda(id, codigo, descricao);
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
