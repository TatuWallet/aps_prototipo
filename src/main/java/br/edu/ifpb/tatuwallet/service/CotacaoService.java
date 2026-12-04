package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.PrecoHistoricoDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serviço responsável pelo gerenciamento e consulta de cotações de criptomoedas (UC-17 a UC-20).
 */
public class CotacaoService {

    private final PrecoHistoricoDAO precoHistoricoDAO;
    private final CriptomoedaDAO criptomoedaDAO;

    public CotacaoService(PrecoHistoricoDAO precoHistoricoDAO, CriptomoedaDAO criptomoedaDAO) {
        this.precoHistoricoDAO = Objects.requireNonNull(precoHistoricoDAO, "precoHistoricoDAO é obrigatório.");
        this.criptomoedaDAO = Objects.requireNonNull(criptomoedaDAO, "criptomoedaDAO é obrigatório.");
    }

    public PrecoHistorico inserir(Long criptomoedaId, BigDecimal preco, LocalDateTime dataHora) {
        Criptomoeda criptomoeda = buscarCriptomoeda(criptomoedaId);
        validarPreco(preco);
        LocalDateTime dataEfetiva = dataHora != null ? dataHora : LocalDateTime.now();
        return precoHistoricoDAO.inserir(new PrecoHistorico(null, criptomoeda, preco, dataEfetiva));
    }

    public List<PrecoHistorico> listarHistorico(Long criptomoedaId, LocalDateTime de, LocalDateTime ate) {
        return precoHistoricoDAO.listarFiltrado(criptomoedaId, de, ate);
    }

    public Optional<PrecoHistorico> ultimaCotacao(Long criptomoedaId) {
        if (criptomoedaId == null) {
            throw new ValidacaoException("O id da criptomoeda é obrigatório.");
        }
        return precoHistoricoDAO.buscarUltimaPorCriptomoeda(criptomoedaId);
    }

    public List<PrecoHistorico> listarUltimasPorCriptomoeda() {
        return precoHistoricoDAO.listarUltimasPorCriptomoeda();
    }

    public PrecoHistorico alterar(Long id, BigDecimal novoPreco, LocalDateTime novaDataHora) {
        PrecoHistorico existente = buscarPorId(id);
        validarPreco(novoPreco);
        existente.setPreco(novoPreco);
        if (novaDataHora != null) {
            existente.setDataHora(novaDataHora);
        }
        precoHistoricoDAO.atualizar(existente);
        return existente;
    }

    public void remover(Long id) {
        buscarPorId(id);
        precoHistoricoDAO.remover(id);
    }

    private PrecoHistorico buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id da cotação é obrigatório.");
        }
        return precoHistoricoDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Cotação não encontrada para o id: " + id));
    }

    private Criptomoeda buscarCriptomoeda(Long criptomoedaId) {
        if (criptomoedaId == null) {
            throw new ValidacaoException("O id da criptomoeda é obrigatório.");
        }
        return criptomoedaDAO.buscarPorId(criptomoedaId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Criptomoeda não encontrada para o id: " + criptomoedaId));
    }

    private void validarPreco(BigDecimal preco) {
        if (preco == null) {
            throw new ValidacaoException("O preço da cotação é obrigatório.");
        }
        if (preco.signum() < 0) {
            throw new ValidacaoException("O preço da cotação não pode ser negativo: " + preco);
        }
    }
}
