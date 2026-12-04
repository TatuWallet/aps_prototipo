package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaldoServiceTest {

    /** Conta 0 da pool padrão do Anvil. */
    private static final String CONTA_ANVIL_0 = "0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266";
    /** Conta 1 da pool padrão do Anvil. */
    private static final String CONTA_ANVIL_1 = "0x70997970c51812dc3a010c7d01b50e0d17dc79c8";

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final SaldoDAO saldoDAO = new SaldoDAO();
    private final AnvilClient anvil = new AnvilClient();

    private final SaldoService service = new SaldoService(saldoDAO, carteiraDAO, anvil);
    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private Carteira criarCarteira(String endereco) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Saldo " + s, "saldo-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "Snapshot", u));
    }

    @Test
    void deveRegistrarSnapshotComSaldoOnChainEListarCronologicamente() {
        validarEndpointTeste();
        Assumptions.assumeTrue(anvil.estaDisponivel(), "Anvil indisponível em " + anvil.getRpcUrl());

        Carteira carteira = criarCarteira(CONTA_ANVIL_0);
        BigDecimal saldoOnChain = anvil.obterSaldoEth(CONTA_ANVIL_0);

        Saldo snapshot = service.registrarSnapshot(carteira.getId());

        assertNotNull(snapshot.getId());
        assertEquals("ETH", snapshot.getAtivo());
        assertNotNull(snapshot.getDataHora());
        assertEquals(0, saldoOnChain.compareTo(snapshot.getValorEth()),
                "O snapshot deve refletir o saldo on-chain da carteira");

        Saldo persistido = saldoDAO.buscarPorId(snapshot.getId()).orElseThrow();
        assertEquals(0, saldoOnChain.compareTo(persistido.getValorEth()));

        // consultarSaldoOnChain não deve gravar novos snapshots
        BigDecimal saldoConsultado = service.consultarSaldoOnChain(carteira.getId());
        assertEquals(0, saldoOnChain.compareTo(saldoConsultado));
        assertEquals(1, service.listar(carteira.getId(), "eth", null, null).size());

        service.registrarSnapshot(carteira.getId());
        List<Saldo> historico = service.listar(carteira.getId(), "ETH", null, null);
        assertEquals(2, historico.size());
        assertFalse(historico.get(0).getDataHora().isAfter(historico.get(1).getDataHora()),
                "A listagem deve vir em ordem cronológica");

        assertTrue(service.listar(999999999L, null, null, null).isEmpty());
    }

    private void validarEndpointTeste() {
        if (!Boolean.getBoolean("tatuwallet.test")) {
            throw new AssertionError("Operação blockchain de integração exige o marcador tatuwallet.test do Surefire.");
        }
        java.net.URI uri;
        try {
            uri = java.net.URI.create(anvil.getRpcUrl());
        } catch (IllegalArgumentException erro) {
            throw new AssertionError("URL de teste inválida para operação blockchain.", erro);
        }
        String host = uri.getHost();
        boolean loopback = "localhost".equalsIgnoreCase(host) || "::1".equals(host)
                || "127.0.0.1".equals(host);
        if (!"http".equalsIgnoreCase(uri.getScheme()) || !loopback || uri.getPort() != 8546) {
            throw new AssertionError("Operação blockchain exige exclusivamente HTTP loopback na porta 8546.");
        }
    }

    @Test
    void deveRejeitarValorNegativoEAceitarAlteracaoDeSnapshotExistente() {
        Carteira carteira = criarCarteira(CONTA_ANVIL_1);
        Saldo snapshot = saldoDAO.inserir(new Saldo(null, carteira, "ETH", new BigDecimal("1.0"), null));

        assertThrows(ValidacaoException.class, () -> service.alterar(snapshot.getId(), new BigDecimal("-0.5")));
        assertEquals(0, new BigDecimal("1.0").compareTo(
                saldoDAO.buscarPorId(snapshot.getId()).orElseThrow().getValorEth()));

        Saldo alterado = service.alterar(snapshot.getId(), new BigDecimal("2.75"));
        assertEquals(0, new BigDecimal("2.75").compareTo(alterado.getValorEth()));
        assertEquals(0, new BigDecimal("2.75").compareTo(
                saldoDAO.buscarPorId(snapshot.getId()).orElseThrow().getValorEth()));

        assertThrows(ValidacaoException.class, () -> service.alterar(null, BigDecimal.ONE));
        assertThrows(RegistroNaoEncontradoException.class, () -> service.alterar(999999999L, BigDecimal.ONE));
        assertThrows(RegistroNaoEncontradoException.class, () -> service.remover(999999999L));

        service.remover(snapshot.getId());
        assertTrue(saldoDAO.buscarPorId(snapshot.getId()).isEmpty());
    }

    @Test
    void deveLancarAnvilIndisponivelENaoGravarSnapshotQuandoNoEstiverFora() {
        AnvilClient offline = new AnvilClient("http://127.0.0.1:1");
        SaldoService serviceOffline = new SaldoService(saldoDAO, carteiraDAO, offline);
        Carteira carteira = criarCarteira(CONTA_ANVIL_0);

        assertThrows(AnvilIndisponivelException.class, () -> serviceOffline.registrarSnapshot(carteira.getId()));
        assertTrue(serviceOffline.listar(carteira.getId(), null, null, null).isEmpty(),
                "Nenhum snapshot deve ser gravado quando o Anvil falha");

        // A carteira precisa existir antes de qualquer chamada de rede
        assertThrows(RegistroNaoEncontradoException.class, () -> serviceOffline.registrarSnapshot(999999999L));
        assertTrue(serviceOffline.listar(carteira.getId(), null, null, null).isEmpty());
    }
}
