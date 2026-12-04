package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.model.Transacao.Papel;
import br.edu.ifpb.tatuwallet.model.Usuario;
import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransacaoServiceTest {

    /** Conta 0 da pool padrão do Anvil. */
    private static final String CONTA_ANVIL_0 = "0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266";
    /** Conta 1 da pool padrão do Anvil. */
    private static final String CONTA_ANVIL_1 = "0x70997970c51812dc3a010c7d01b50e0d17dc79c8";
    /** Endereço sintaticamente válido que não pertence à pool do Anvil. */
    private static final String CONTA_FORA_DA_POOL = "0x9999999999999999999999999999999999999999";

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private final AnvilClient anvil = new AnvilClient();

    private final TransacaoService service = new TransacaoService(carteiraDAO, transacaoDAO, anvil);
    private final List<Long> usuariosCriados = new ArrayList<>();
    private final List<HttpServer> servidores = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (HttpServer servidor : servidores) {
            servidor.stop(0);
        }
        servidores.clear();
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private AnvilClient anvilSimulado(List<String> contas, AtomicInteger chamadas, String resultado) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            chamadas.incrementAndGet();
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String metodo = new Gson().fromJson(requestBody, JsonObject.class).get("method").getAsString();
            Object rpcResult = switch (metodo) {
                case "eth_accounts" -> contas;
                case "eth_getBalance" -> "0xde0b6b3a7640000";
                case "eth_sendTransaction" -> resultado;
                case "eth_getTransactionReceipt" -> JsonNull.INSTANCE;
                default -> throw new IllegalArgumentException("Método RPC inesperado: " + metodo);
            };
            byte[] body = new Gson().toJson(Map.of("jsonrpc", "2.0", "id", 1, "result", rpcResult))
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        servidores.add(server);
        return new AnvilClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    private AnvilClient anvilSimulado(List<String> contas, AtomicInteger chamadas) throws IOException {
        return anvilSimulado(contas, chamadas, null);
    }

    private Carteira criarCarteira(String endereco) {
        return criarCarteira(endereco, TipoCarteira.CRIADA);
    }

    private Carteira criarCarteira(String endereco, TipoCarteira tipo) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Tx " + s, "tx-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return carteiraDAO.inserir(new Carteira(null, endereco, tipo, "TxWallet", u));
    }

    private void exigirAnvil() {
        if (!Boolean.getBoolean("tatuwallet.test")) {
            throw new AssertionError("Operação blockchain de integração exige o marcador tatuwallet.test do Surefire.");
        }
        try {
            java.net.URI uri = java.net.URI.create(anvil.getRpcUrl());
            String host = uri.getHost();
            boolean loopback = "localhost".equalsIgnoreCase(host) || "::1".equals(host)
                    || "127.0.0.1".equals(host);
            if (!"http".equalsIgnoreCase(uri.getScheme()) || !loopback || uri.getPort() != 8546) {
                throw new AssertionError("Operação blockchain exige exclusivamente HTTP loopback na porta 8546.");
            }
        } catch (IllegalArgumentException erro) {
            throw new AssertionError("URL de teste inválida para operação blockchain.", erro);
        }
        Assumptions.assumeTrue(anvil.estaDisponivel(), "Anvil indisponível em " + anvil.getRpcUrl());
    }

    private String hashInexistente() {
        return "0x" + UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    private Transacao inserirPendente(Carteira origem, String hash) {
        return transacaoDAO.inserir(new Transacao(
                null, origem, CONTA_ANVIL_1, new BigDecimal("0.1"), hash, StatusTransacao.PENDENTE, null));
    }

    @Test
    void deveConsultarPendentesDaCarteiraDestinatariaEReportarFalhas() {
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        Carteira destino = criarCarteira(CONTA_ANVIL_1, TipoCarteira.IMPORTADA);
        var relacionada = inserirPendente(origem, hashInexistente());
        var alheia = transacaoDAO.inserir(new Transacao(null, origem, CONTA_FORA_DA_POOL,
                BigDecimal.ONE, hashInexistente(), StatusTransacao.PENDENTE, null));
        List<String> consultadas = new ArrayList<>();
        AnvilClient indisponivel = new AnvilClient("http://127.0.0.1:1") {
            @Override public java.util.Optional<br.edu.ifpb.tatuwallet.blockchain.ReciboTransacao> obterRecibo(String hash) {
                consultadas.add(hash);
                throw new AnvilIndisponivelException("Indisponibilidade simulada para o teste.");
            }
        };
        var filtrado = new TransacaoService(carteiraDAO, transacaoDAO, indisponivel);
        assertEquals(new TransacaoService.ResultadoPendentes(0, 1, true),
                filtrado.atualizarPendentes(List.of(destino)));
        assertEquals(List.of(relacionada.getHash()), consultadas);
        assertEquals(StatusTransacao.PENDENTE, transacaoDAO.buscarPorId(relacionada.getId()).orElseThrow().getStatus());
        assertEquals(StatusTransacao.PENDENTE, transacaoDAO.buscarPorId(alheia.getId()).orElseThrow().getStatus());
    }

    @Test
    void deveEnviarTransacaoEPersistirComStatusConfirmado() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);

        BigDecimal saldoDestinoAntes = anvil.obterSaldoEth(CONTA_ANVIL_1);
        Transacao tx = service.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.5"));

        assertNotNull(tx.getId());
        assertNotNull(tx.getHash());
        assertEquals(66, tx.getHash().length(), "O hash deve ter 0x + 64 caracteres hexadecimais");
        assertEquals(CONTA_ANVIL_1, tx.getEnderecoDestino());
        assertEquals(StatusTransacao.CONFIRMADA, tx.getStatus());

        Transacao doBanco = transacaoDAO.buscarPorId(tx.getId()).orElseThrow();
        assertEquals(tx.getHash(), doBanco.getHash());
        assertEquals(StatusTransacao.CONFIRMADA, doBanco.getStatus());
        assertEquals(0, new BigDecimal("0.5").compareTo(doBanco.getValorEth()));

        BigDecimal saldoDestinoDepois = anvil.obterSaldoEth(CONTA_ANVIL_1);
        assertEquals(0, saldoDestinoAntes.add(new BigDecimal("0.5")).compareTo(saldoDestinoDepois),
                "O saldo do destino deve subir exatamente o valor enviado");
    }

    @Test
    void deveRejeitarDestinoInvalidoOuValorNaoPositivoSemTocarNaRedeNemPersistir() {
        // Cliente apontando para porta fechada: se houvesse chamada de rede, a exceção seria outra
        TransacaoService semRede = new TransacaoService(
                carteiraDAO, transacaoDAO, new AnvilClient("http://127.0.0.1:1"));
        Carteira origem = criarCarteira(CONTA_ANVIL_0);

        assertThrows(ValidacaoException.class, () -> semRede.enviar(origem.getId(), "0x123", BigDecimal.ONE));
        assertThrows(ValidacaoException.class, () -> semRede.enviar(origem.getId(), null, BigDecimal.ONE));
        assertThrows(ValidacaoException.class,
                () -> semRede.enviar(origem.getId(), CONTA_ANVIL_1, BigDecimal.ZERO));
        assertThrows(ValidacaoException.class,
                () -> semRede.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("-1")));
        assertThrows(RegistroNaoEncontradoException.class,
                () -> semRede.enviar(999999999L, CONTA_ANVIL_1, BigDecimal.ONE));

        assertTrue(transacaoDAO.listarPorCarteira(origem).isEmpty(), "Nada deve ser persistido");
    }

    @Test
    void deveLancarSaldoInsuficienteSemPersistir() {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        BigDecimal acimaDoSaldo = anvil.obterSaldoEth(CONTA_ANVIL_0).add(BigDecimal.ONE);

        SaldoInsuficienteException erro = assertThrows(SaldoInsuficienteException.class,
                () -> service.enviar(origem.getId(), CONTA_ANVIL_1, acimaDoSaldo));

        assertNotNull(erro.getSaldoDisponivel());
        assertTrue(transacaoDAO.listarPorCarteira(origem).isEmpty(), "Nada deve ser persistido");
    }

    @Test
    void deveRejeitarOrigemForaDaPoolDoAnvilSemPersistir() {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_FORA_DA_POOL);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> service.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));

        assertTrue(erro.getMessage().contains("pool"),
                "A mensagem deve explicar que o Anvil só assina contas da própria pool: " + erro.getMessage());
        assertTrue(transacaoDAO.listarPorCarteira(origem).isEmpty(), "Nada deve ser persistido");
    }

    @Test
    void deveRejeitarCarteiraImportadaAntesDeSaldoEnvioOuPersistencia() throws IOException {
        Usuario usuario = usuarioDAO.inserir(new Usuario(null, "Importada", "importada-"
                + UUID.randomUUID().toString().substring(0, 8) + "@tatu.edu.br"));
        usuariosCriados.add(usuario.getId());
        Carteira importadaNaPool = carteiraDAO.inserir(new Carteira(
                null, CONTA_ANVIL_0, TipoCarteira.IMPORTADA, "Importada na pool", usuario));
        Carteira importadaForaDaPool = carteiraDAO.inserir(new Carteira(
                null, CONTA_FORA_DA_POOL, TipoCarteira.IMPORTADA, "Importada externa", usuario));
        AtomicInteger chamadasRpc = new AtomicInteger();
        TransacaoService serviceSimulado = new TransacaoService(carteiraDAO, transacaoDAO,
                anvilSimulado(List.of(CONTA_ANVIL_0), chamadasRpc));

        ValidacaoException naPool = assertThrows(ValidacaoException.class,
                () -> serviceSimulado.enviar(importadaNaPool.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));
        assertEquals("Carteiras importadas não podem enviar transações.", naPool.getMessage());
        assertEquals(0, chamadasRpc.get(), "A rejeição pelo tipo deve ocorrer antes de qualquer chamada RPC.");

        ValidacaoException foraDaPool = assertThrows(ValidacaoException.class,
                () -> serviceSimulado.enviar(importadaForaDaPool.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));
        assertEquals("Carteiras importadas não podem enviar transações.", foraDaPool.getMessage());
        assertEquals(0, chamadasRpc.get());
        assertTrue(transacaoDAO.listarPorCarteira(importadaNaPool).isEmpty());
        assertTrue(transacaoDAO.listarPorCarteira(importadaForaDaPool).isEmpty());
    }

    @Test
    void carteiraCriadaNaPoolProssegueNoFluxoDeEnvioSimulado() throws IOException {
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        AtomicInteger chamadasRpc = new AtomicInteger();
        TransacaoService serviceSimulado = new TransacaoService(carteiraDAO, transacaoDAO,
                anvilSimulado(List.of(CONTA_ANVIL_0), chamadasRpc, "0x" + "a".repeat(64)));

        Transacao enviada = assertDoesNotThrow(
                () -> serviceSimulado.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));
        assertNotNull(enviada.getId());
        assertEquals("0x" + "a".repeat(64), enviada.getHash());
        assertEquals(StatusTransacao.PENDENTE, enviada.getStatus());
        assertTrue(chamadasRpc.get() >= 4,
                "A carteira CRIADA na pool deve prosseguir para pool, saldo, envio e consulta de recibo.");
        assertEquals(1, transacaoDAO.listarPorCarteira(origem).size());
    }

    @Test
    void carteiraCriadaForaDaPoolContinuaRejeitada() throws IOException {
        Carteira origem = criarCarteira(CONTA_FORA_DA_POOL);
        AtomicInteger chamadasRpc = new AtomicInteger();
        TransacaoService serviceSimulado = new TransacaoService(carteiraDAO, transacaoDAO,
                anvilSimulado(List.of(CONTA_ANVIL_0), chamadasRpc));

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> serviceSimulado.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));

        assertTrue(erro.getMessage().contains("pool"));
        assertEquals(1, chamadasRpc.get(), "A única chamada permitida é a listagem da pool.");
        assertTrue(transacaoDAO.listarPorCarteira(origem).isEmpty());
    }

    @Test
    void deveFalharSemPersistirQuandoAnvilEstiverFora() {
        TransacaoService semAnvil = new TransacaoService(
                carteiraDAO, transacaoDAO, new AnvilClient("http://127.0.0.1:1"));
        Carteira origem = criarCarteira(CONTA_ANVIL_0);

        assertThrows(AnvilIndisponivelException.class,
                () -> semAnvil.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.1")));

        assertTrue(transacaoDAO.listarPorCarteira(origem).isEmpty(), "Nada deve ser persistido");
    }

    @Test
    void deveManterPendenteQuandoHashNaoTemReciboENaoConsultarRedeSeStatusJaFinal() {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        Transacao pendente = inserirPendente(origem, hashInexistente());

        Transacao aposConsulta = service.atualizarStatus(pendente.getId());
        assertEquals(StatusTransacao.PENDENTE, aposConsulta.getStatus());
        assertEquals(StatusTransacao.PENDENTE,
                transacaoDAO.buscarPorId(pendente.getId()).orElseThrow().getStatus());

        // Status já final: devolve sem tocar na rede (por isso o cliente offline não pode lançar)
        Transacao finalizada = transacaoDAO.inserir(new Transacao(
                null, origem, CONTA_ANVIL_1, new BigDecimal("0.2"),
                hashInexistente(), StatusTransacao.CONFIRMADA, null));
        TransacaoService semAnvil = new TransacaoService(
                carteiraDAO, transacaoDAO, new AnvilClient("http://127.0.0.1:1"));

        Transacao devolvida = semAnvil.atualizarStatus(finalizada.getId());
        assertEquals(StatusTransacao.CONFIRMADA, devolvida.getStatus());

        assertThrows(RegistroNaoEncontradoException.class, () -> service.atualizarStatus(999999999L));
        assertThrows(ValidacaoException.class, () -> service.atualizarStatus(null));

        transacaoDAO.remover(pendente.getId());
    }

    @Test
    void deveListarHistoricoNaOrigemENoDestino() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        Carteira destino = criarCarteira(CONTA_ANVIL_1);

        Transacao tx = service.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.3"));

        List<Transacao> historicoOrigem = service.listarHistorico(origem.getId());
        List<Transacao> historicoDestino = service.listarHistorico(destino.getId());

        assertTrue(historicoOrigem.stream().anyMatch(t -> t.getId().equals(tx.getId())),
                "A transação deve aparecer no histórico da origem");
        assertTrue(historicoDestino.stream().anyMatch(t -> t.getId().equals(tx.getId())),
                "A transação deve aparecer no histórico do destino por endereço");
    }

    @Test
    void deveIdentificarOrigemEmEnvioParaEnderecoNaoCadastrado() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        assertTrue(carteiraDAO.buscarPorEnderecoGlobal(CONTA_FORA_DA_POOL).isEmpty());

        Transacao enviada = service.enviar(origem.getId(), CONTA_FORA_DA_POOL, new BigDecimal("0.01"));
        List<Transacao> historico = service.listarHistorico(origem.getId());

        assertEquals(List.of(enviada), historico);
        Transacao registro = historico.get(0);
        assertEquals(CONTA_FORA_DA_POOL, registro.getEnderecoDestino());
        assertEquals(Papel.ORIGEM, registro.identificarPapel(List.of(origem)));
    }

    @Test
    void deveIdentificarDestinoImportadoComCapitalizacaoDiferente() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);
        String enderecoMaiusculo = "0x" + CONTA_ANVIL_1.substring(2).toUpperCase(Locale.ROOT);
        Carteira importada = criarCarteira(enderecoMaiusculo, TipoCarteira.IMPORTADA);
        Carteira alheia = criarCarteira(CONTA_FORA_DA_POOL);

        Transacao enviada = service.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.02"));
        List<Transacao> historico = service.listarHistorico(importada.getId());

        assertEquals(List.of(enviada), historico);
        assertEquals(Papel.DESTINO, historico.get(0).identificarPapel(List.of(importada)));
        assertTrue(service.listarHistorico(alheia.getId()).isEmpty());
    }

    @Test
    void deveRegistrarAutoenvioUmaVezComAmbosOsPapeis() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira carteira = criarCarteira(CONTA_ANVIL_0);

        Transacao enviada = service.enviar(carteira.getId(), carteira.getEndereco(), new BigDecimal("0.03"));
        List<Transacao> historico = service.listarHistorico(carteira.getId());

        assertEquals(StatusTransacao.CONFIRMADA, enviada.getStatus());
        assertEquals(List.of(enviada), historico);
        assertEquals(Papel.AMBOS, historico.get(0).identificarPapel(List.of(carteira)));
    }

    @Test
    void deveAtualizarPendentesEContarMudancas() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);

        Transacao semRecibo1 = inserirPendente(origem, hashInexistente());
        Transacao semRecibo2 = inserirPendente(origem, hashInexistente());

        // Transação real já minerada no Anvil, mas ainda PENDENTE no banco
        String hashReal = anvil.enviarTransacao(CONTA_ANVIL_0, CONTA_ANVIL_1, new BigDecimal("0.4"));
        Transacao pendenteReal = inserirPendente(origem, hashReal);

        int mudaram = service.atualizarPendentes();

        assertTrue(mudaram >= 1, "Ao menos a transação com recibo deve mudar de status");
        assertEquals(StatusTransacao.CONFIRMADA,
                transacaoDAO.buscarPorId(pendenteReal.getId()).orElseThrow().getStatus());
        assertEquals(StatusTransacao.PENDENTE,
                transacaoDAO.buscarPorId(semRecibo1.getId()).orElseThrow().getStatus());
        assertEquals(StatusTransacao.PENDENTE,
                transacaoDAO.buscarPorId(semRecibo2.getId()).orElseThrow().getStatus());
    }

    @Test
    void deveRemoverApenasORegistroLocal() throws SaldoInsuficienteException {
        exigirAnvil();
        Carteira origem = criarCarteira(CONTA_ANVIL_0);

        Transacao tx1 = service.enviar(origem.getId(), CONTA_ANVIL_1, new BigDecimal("0.1"));
        Transacao tx2 = inserirPendente(origem, hashInexistente());

        assertThrows(RegistroNaoEncontradoException.class, () -> service.removerRegistro(999999999L));

        service.removerRegistro(tx1.getId());

        assertTrue(transacaoDAO.buscarPorId(tx1.getId()).isEmpty(), "O registro local deve ser removido");
        assertTrue(transacaoDAO.buscarPorId(tx2.getId()).isPresent(), "Demais registros devem permanecer");
    }
}
