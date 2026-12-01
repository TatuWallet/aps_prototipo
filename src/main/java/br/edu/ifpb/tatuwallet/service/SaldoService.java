package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Serviço responsável por consulta e registro de saldos das carteiras (UC-09 a UC-12).
 *
 * <p>Os saldos são sempre lidos do nó Anvil e persistidos como snapshots locais no ativo ETH,
 * preservando o histórico cronológico de consultas.</p>
 */
public class SaldoService {

    /** Ativo único suportado pela consulta on-chain atual. */
    public static final String ATIVO_ETH = "ETH";

    private final SaldoDAO saldoDAO;
    private final CarteiraDAO carteiraDAO;
    private final AnvilClient anvilClient;

    public SaldoService(SaldoDAO saldoDAO, CarteiraDAO carteiraDAO, AnvilClient anvilClient) {
        this.saldoDAO = Objects.requireNonNull(saldoDAO, "saldoDAO é obrigatório.");
        this.carteiraDAO = Objects.requireNonNull(carteiraDAO, "carteiraDAO é obrigatório.");
        this.anvilClient = Objects.requireNonNull(anvilClient, "anvilClient é obrigatório.");
    }

    /**
     * Consulta o saldo on-chain da carteira e persiste um snapshot no ativo ETH (UC-09).
     *
     * <p>A carteira é validada antes de qualquer chamada de rede. Se o Anvil falhar, a exceção
     * sobe para o chamador e nenhum snapshot é gravado.</p>
     *
     * @param carteiraId identificador da carteira
     * @return snapshot persistido
     */
    public Saldo registrarSnapshot(Long carteiraId) {
        Carteira carteira = buscarCarteira(carteiraId);
        BigDecimal saldoEth = anvilClient.obterSaldoEth(carteira.getEndereco());
        return saldoDAO.inserir(new Saldo(null, carteira, ATIVO_ETH, saldoEth, null));
    }

    /**
     * Consulta o saldo atual em ETH direto no nó, sem gravar snapshot (UC-10).
     *
     * @param carteiraId identificador da carteira
     * @return saldo on-chain em ETH
     */
    public BigDecimal consultarSaldoOnChain(Long carteiraId) {
        Carteira carteira = buscarCarteira(carteiraId);
        return anvilClient.obterSaldoEth(carteira.getEndereco());
    }

    /**
     * Lista snapshots de saldo com filtros opcionais, em ordem cronológica (UC-11).
     *
     * @param carteiraId filtro por carteira; {@code null} lista todas
     * @param ativo      filtro por ativo (comparado em maiúsculas); vazio ou nulo ignora o filtro
     * @param de         limite inferior de data/hora inclusivo; {@code null} ignora
     * @param ate        limite superior de data/hora inclusivo; {@code null} ignora
     * @return snapshots encontrados
     */
    public List<Saldo> listar(Long carteiraId, String ativo, LocalDateTime de, LocalDateTime ate) {
        String ativoFiltro = (ativo == null || ativo.isBlank())
                ? null
                : ativo.trim().toUpperCase(Locale.ROOT);
        return saldoDAO.listarFiltrado(carteiraId, ativoFiltro, de, ate);
    }

    /**
     * Altera o valor de um snapshot existente (UC-12).
     *
     * @param id           identificador do snapshot
     * @param novoValorEth novo valor em ETH, não negativo
     * @return snapshot atualizado
     */
    public Saldo alterar(Long id, BigDecimal novoValorEth) {
        Saldo saldo = buscarPorId(id);
        if (novoValorEth == null) {
            throw new ValidacaoException("O valor do saldo é obrigatório.");
        }
        if (novoValorEth.signum() < 0) {
            throw new ValidacaoException("O valor do saldo não pode ser negativo: " + novoValorEth);
        }
        saldo.setValorEth(novoValorEth);
        saldoDAO.atualizar(saldo);
        return saldo;
    }

    /**
     * Remove um snapshot de saldo.
     *
     * @param id identificador do snapshot
     */
    public void remover(Long id) {
        buscarPorId(id);
        saldoDAO.remover(id);
    }

    private Saldo buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id do saldo é obrigatório.");
        }
        return saldoDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Saldo não encontrado para o id: " + id));
    }

    private Carteira buscarCarteira(Long carteiraId) {
        if (carteiraId == null) {
            throw new ValidacaoException("O id da carteira é obrigatório.");
        }
        return carteiraDAO.buscarPorId(carteiraId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(
                        "Carteira não encontrada para o id: " + carteiraId));
    }
}

