package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.blockchain.ReciboTransacao;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.BlockchainException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;
import br.edu.ifpb.tatuwallet.util.ValidadorSaldo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Serviço responsável pelas regras de negócio de transações na blockchain (UC-13 a UC-16).
 *
 * <p>O Anvil assina as transações com a própria pool de contas via {@code eth_sendTransaction};
 * este serviço nunca lida com chaves privadas.</p>
 */
public class TransacaoService {

    private static final Logger LOGGER = Logger.getLogger(TransacaoService.class.getName());

    private final CarteiraDAO carteiraDAO;
    private final TransacaoDAO transacaoDAO;
    private final AnvilClient anvilClient;

    public TransacaoService(CarteiraDAO carteiraDAO, TransacaoDAO transacaoDAO, AnvilClient anvilClient) {
        this.carteiraDAO = Objects.requireNonNull(carteiraDAO, "carteiraDAO é obrigatório.");
        this.transacaoDAO = Objects.requireNonNull(transacaoDAO, "transacaoDAO é obrigatório.");
        this.anvilClient = Objects.requireNonNull(anvilClient, "anvilClient é obrigatório.");
    }

    /**
     * Envia ETH de uma carteira de origem para um endereço de destino na blockchain (UC-13).
     *
     * <p>Validações em ordem: carteira de origem existe, valor positivo e endereço de destino
     * válido, origem presente na pool de contas do Anvil e saldo on-chain suficiente. Somente
     * depois de receber o hash do Anvil a transação é persistida com status {@code PENDENTE},
     * e então {@link #atualizarStatus(Long)} é chamado uma vez ao final (UC-15). Se a consulta
     * de status falhar, a transação já foi enviada on-chain: o status permanece
     * {@code PENDENTE}, o aviso é registrado em log e a transação é devolvida normalmente.</p>
     *
     * @param carteiraOrigemId identificador da carteira de origem
     * @param enderecoDestino  endereço Ethereum de destino
     * @param valorEth          valor a enviar em ETH
     * @return transação persistida
     * @throws SaldoInsuficienteException se o saldo on-chain da origem for insuficiente
     */
    public Transacao enviar(Long carteiraOrigemId, String enderecoDestino, BigDecimal valorEth)
            throws SaldoInsuficienteException {
        Carteira origem = buscarCarteira(carteiraOrigemId);
        if (origem.getTipo() != TipoCarteira.CRIADA) {
            throw new ValidacaoException("Carteiras importadas não podem enviar transações.");
        }

        String destinoNormalizado = validarDestino(enderecoDestino);
        validarValor(valorEth);

        validarOrigemNaPool(origem);

        BigDecimal saldoOrigem = anvilClient.obterSaldoEth(origem.getEndereco());
        ValidadorSaldo.verificar(saldoOrigem, valorEth);

        String hash = anvilClient.enviarTransacao(origem.getEndereco(), destinoNormalizado, valorEth);
        Transacao persistida = transacaoDAO.inserir(new Transacao(
                null,
                origem,
                destinoNormalizado,
                valorEth,
                hash,
                StatusTransacao.PENDENTE,
                null
        ));

        try {
            return atualizarStatus(persistida.getId());
        } catch (BlockchainException e) {
            LOGGER.log(Level.WARNING,
                    "Transação " + persistida.getId() + " enviada on-chain, mas não foi possível "
                            + "confirmar o status; permanece PENDENTE (hash=" + hash + ").",
                    e);
            return persistida;
        }
    }

    /**
     * Atualiza o status de uma transação pendente consultando o recibo on-chain (UC-15).
     *
     * <p>Se a transação já não estiver {@code PENDENTE}, devolve-a sem consultar a rede. Sem
     * recibo, mantém {@code PENDENTE}.</p>
     *
     * @param transacaoId identificador da transação
     * @return transação com o status atualizado
     */
    public Transacao atualizarStatus(Long transacaoId) {
        Transacao transacao = buscarTransacao(transacaoId);
        if (transacao.getStatus() != StatusTransacao.PENDENTE) {
            return transacao;
        }

        String hash = transacao.getHash();
        if (hash == null || hash.isBlank()) {
            return transacao;
        }

        Optional<ReciboTransacao> recibo = anvilClient.obterRecibo(hash);
        if (recibo.isEmpty()) {
            return transacao;
        }

        StatusTransacao novoStatus = recibo.get().status();
        if (novoStatus == StatusTransacao.PENDENTE) {
            return transacao;
        }

        transacaoDAO.atualizarStatus(transacao.getId(), novoStatus);
        transacao.setStatus(novoStatus);
        return transacao;
    }

    /**
     * Percorre todas as transações pendentes tentando atualizar seus status (UC-16).
     *
     * <p>Uma falha em uma transação é registrada em log e não interrompe as demais.</p>
     *
     * @return quantas transações mudaram de status
     */
    public int atualizarPendentes() {
        return consultarPendentes(transacaoDAO.listarPendentes()).atualizadas();
    }

    /** Atualiza pendentes relacionadas às carteiras consultadas pela interface gráfica. */
    public ResultadoPendentes atualizarPendentes(List<Carteira> carteiras) {
        var pendentes = transacaoDAO.listarPendentes().stream()
                .filter(t -> t.identificarPapel(carteiras) != Transacao.Papel.INDEFINIDO)
                .toList();
        return consultarPendentes(pendentes);
    }

    public record ResultadoPendentes(int atualizadas, int falhas, boolean anvilIndisponivel) {}

    private ResultadoPendentes consultarPendentes(List<Transacao> pendentes) {
        int mudaram = 0;
        int falhas = 0;
        boolean anvilIndisponivel = false;
        for (Transacao transacao : pendentes) {
            StatusTransacao antes = transacao.getStatus();
            try {
                StatusTransacao depois = atualizarStatus(transacao.getId()).getStatus();
                if (depois != antes) {
                    mudaram++;
                }
            } catch (RuntimeException e) {
                falhas++;
                anvilIndisponivel |= e instanceof AnvilIndisponivelException;
                LOGGER.log(Level.WARNING,
                        "Erro ao atualizar status da transação " + transacao.getId(), e);
            }
        }
        return new ResultadoPendentes(mudaram, falhas, anvilIndisponivel);
    }

    /**
     * Lista o histórico de transações de uma carteira, como origem ou destino (UC-14).
     *
     * @param carteiraId identificador da carteira
     * @return transações da carteira, em ordem cronológica
     */
    public List<Transacao> listarHistorico(Long carteiraId) {
        Carteira carteira = buscarCarteira(carteiraId);
        return transacaoDAO.listarPorCarteira(carteira);
    }

    /**
     * Remove apenas o registro local da transação.
     *
     * <p>A transação já enviada na blockchain é irreversível: a remoção aqui não desfaz nem
     * altera o que ocorreu on-chain, apenas apaga o espelho local do banco.</p>
     *
     * @param id identificador do registro local
     */
    public void removerRegistro(Long id) {
        buscarTransacao(id);
        transacaoDAO.remover(id);
    }

    private Transacao buscarTransacao(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id da transação é obrigatório.");
        }
        return transacaoDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Transação não encontrada para o id: " + id));
    }

    private Carteira buscarCarteira(Long carteiraId) {
        if (carteiraId == null) {
            throw new ValidacaoException("O id da carteira é obrigatório.");
        }
        return carteiraDAO.buscarPorId(carteiraId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(
                        "Carteira não encontrada para o id: " + carteiraId));
    }

    private String validarDestino(String enderecoDestino) {
        try {
            return ValidadorEndereco.normalizar(enderecoDestino);
        } catch (IllegalArgumentException e) {
            throw new ValidacaoException(e.getMessage(), e);
        }
    }

    private void validarValor(BigDecimal valorEth) {
        if (valorEth == null || valorEth.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidacaoException("O valor da transação deve ser maior que zero.");
        }
    }

    private void validarOrigemNaPool(Carteira origem) {
        String endereco = origem.getEndereco().toLowerCase(Locale.ROOT);
        boolean naPool = anvilClient.listarContas().stream()
                .anyMatch(conta -> conta.toLowerCase(Locale.ROOT).equals(endereco));
        if (!naPool) {
            throw new ValidacaoException(
                    "A carteira de origem " + origem.getEndereco() + " não está na pool de contas do Anvil. "
                            + "O Anvil só assina transações das contas da própria pool.");
        }
    }
}

