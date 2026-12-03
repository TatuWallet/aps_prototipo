package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CarteiraServiceAnvilTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final SaldoDAO saldoDAO = new SaldoDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private final Gson gson = new Gson();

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

    private Usuario criarUsuario(String prefixo) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Anvil " + prefixo, prefixo + "-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    private String novoEndereco(boolean caixaMista) {
        String hex = (UUID.randomUUID().toString() + UUID.randomUUID().toString())
                .replace("-", "")
                .substring(0, 40);
        if (!caixaMista) {
            return "0x" + hex.toLowerCase(Locale.ROOT);
        }
        StringBuilder sb = new StringBuilder("0x");
        for (int i = 0; i < hex.length(); i++) {
            char c = hex.charAt(i);
            sb.append(i % 2 == 0 ? Character.toUpperCase(c) : Character.toLowerCase(c));
        }
        return sb.toString();
    }

    private AnvilClient anvilSimulado(List<String> contas) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String body = gson.toJson(Map.of("jsonrpc", "2.0", "id", 1, "result", contas));
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        servidores.add(server);
        return new AnvilClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    private CarteiraService novoService(AnvilClient anvilClient) {
        return new CarteiraService(carteiraDAO, usuarioDAO, saldoDAO, transacaoDAO, anvilClient);
    }

    @Test
    void deveSelecionarPrimeiraContaLivreECadastrarComoCriada() throws IOException {
        Usuario usuario = criarUsuario("primeira");
        String conta0 = novoEndereco(true);
        String conta1 = novoEndereco(false);
        CarteiraService service = novoService(anvilSimulado(List.of(conta0, conta1)));

        Carteira criada = service.criarCarteiraAnvil(usuario.getId(), " Principal ");

        assertNotNull(criada.getId());
        assertEquals(conta0.toLowerCase(Locale.ROOT), criada.getEndereco());
        assertEquals(TipoCarteira.CRIADA, criada.getTipo());
        assertEquals("Principal", criada.getApelido());
        assertEquals(usuario.getId(), criada.getUsuario().getId());
    }

    @Test
    void deveSelecionarProximaContaQuandoPrimeiraJaEstiverCadastrada() throws IOException {
        Usuario usuario = criarUsuario("proxima");
        String conta0 = novoEndereco(false);
        String conta1 = novoEndereco(false);
        CarteiraService service = novoService(anvilSimulado(List.of(conta0, conta1)));

        service.importarCarteira(usuario.getId(), conta0, "Existente");
        Carteira criada = service.criarCarteiraAnvil(usuario.getId(), "Segunda");

        assertEquals(conta1, criada.getEndereco());
        assertEquals(TipoCarteira.CRIADA, criada.getTipo());
    }

    @Test
    void deveIgnorarContasDeOutrosUsuariosEComDiferencaDeCapitalizacao() throws IOException {
        Usuario outro = criarUsuario("outro");
        Usuario alvo = criarUsuario("alvo");
        String conta0 = novoEndereco(true);
        String conta1 = novoEndereco(true);
        String conta2 = novoEndereco(false);

        carteiraDAO.inserir(new Carteira(null, conta0.toLowerCase(Locale.ROOT), TipoCarteira.CRIADA, "U1", outro));
        carteiraDAO.inserir(new Carteira(null, conta1.toUpperCase(Locale.ROOT), TipoCarteira.IMPORTADA, "U2", outro));

        CarteiraService service = novoService(anvilSimulado(List.of(conta0, conta1, conta2)));
        Carteira criada = service.criarCarteiraAnvil(alvo.getId(), "Alvo");

        assertEquals(conta2, criada.getEndereco());
        assertEquals(TipoCarteira.CRIADA, criada.getTipo());
    }

    @Test
    void deveRejeitarProprietarioInexistenteEApelidoInvalido() {
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));
        Usuario usuario = criarUsuario("apelido");
        String apelidoLongo = "a".repeat(101);

        assertThrows(RegistroNaoEncontradoException.class,
                () -> service.criarCarteiraAnvil(999999999L, "SemDono"));
        assertThrows(ValidacaoException.class,
                () -> service.criarCarteiraAnvil(usuario.getId(), apelidoLongo));
    }

    @Test
    void deveFalharComOrientacaoQuandoPoolEstiverEsgotada() throws IOException {
        Usuario usuario = criarUsuario("esgotada");
        String conta0 = novoEndereco(false);
        String conta1 = novoEndereco(false);
        carteiraDAO.inserir(new Carteira(null, conta0, TipoCarteira.CRIADA, "C0", usuario));
        carteiraDAO.inserir(new Carteira(null, conta1, TipoCarteira.IMPORTADA, "C1", usuario));

        CarteiraService service = novoService(anvilSimulado(List.of(conta0, conta1)));
        ValidacaoException ex = assertThrows(ValidacaoException.class,
                () -> service.criarCarteiraAnvil(usuario.getId(), "Terceira"));

        assertTrue(ex.getMessage().contains("pool"));
        assertTrue(ex.getMessage().contains("--accounts"));
    }

    @Test
    void devePropagarAnvilIndisponivelSemCadastrarCarteira() {
        Usuario usuario = criarUsuario("offline");
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));

        assertThrows(AnvilIndisponivelException.class,
                () -> service.criarCarteiraAnvil(usuario.getId(), "Offline"));
        assertTrue(service.listarPorUsuario(usuario.getId()).isEmpty());
    }

    @Test
    void deveTentarProximaContaQuandoOcorrerConflitoConcorrenteNaPersistencia() throws IOException {
        Usuario concorrente = criarUsuario("conc");
        Usuario alvo = criarUsuario("alvo-conc");
        String conta0 = novoEndereco(false);
        String conta1 = novoEndereco(false);

        CarteiraDAO daoComColisao = new CarteiraDAO() {
            private boolean colidiu;

            @Override
            public Carteira inserir(Carteira obj) {
                if (!colidiu && conta0.equals(obj.getEndereco())) {
                    colidiu = true;
                    super.inserir(new Carteira(null, conta0, TipoCarteira.CRIADA, "Concorrente", concorrente));
                }
                return super.inserir(obj);
            }
        };

        CarteiraService service = new CarteiraService(
                daoComColisao, usuarioDAO, saldoDAO, transacaoDAO, anvilSimulado(List.of(conta0, conta1)));

        Carteira criada = service.criarCarteiraAnvil(alvo.getId(), "Recuperada");
        assertEquals(conta1, criada.getEndereco());
        assertEquals(1, service.listarPorUsuario(alvo.getId()).size());
    }

    @Test
    void deveLancarErroQuandoTodasAsContasColidiremConcorrentemente() throws IOException {
        Usuario concorrente = criarUsuario("conc-total");
        Usuario alvo = criarUsuario("alvo-total");
        String conta0 = novoEndereco(false);

        CarteiraDAO daoComColisaoTotal = new CarteiraDAO() {
            @Override
            public Carteira inserir(Carteira obj) {
                if (conta0.equals(obj.getEndereco())) {
                    super.inserir(new Carteira(null, conta0, TipoCarteira.CRIADA, "Concorrente", concorrente));
                }
                return super.inserir(obj);
            }
        };

        CarteiraService service = new CarteiraService(
                daoComColisaoTotal, usuarioDAO, saldoDAO, transacaoDAO, anvilSimulado(List.of(conta0)));

        assertThrows(RegistroDuplicadoException.class,
                () -> service.criarCarteiraAnvil(alvo.getId(), "Falha"));
        assertTrue(service.listarPorUsuario(alvo.getId()).isEmpty());
    }

    @Test
    void deveImportarCarteiraManualMesmoComAnvilIndisponivel() {
        Usuario usuario = criarUsuario("importada");
        String endereco = novoEndereco(true);
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));

        Carteira importada = service.importarCarteira(usuario.getId(), endereco, "Externa");

        assertNotNull(importada.getId());
        assertEquals(endereco.toLowerCase(Locale.ROOT), importada.getEndereco());
        assertEquals(TipoCarteira.IMPORTADA, importada.getTipo());
        assertEquals("Externa", importada.getApelido());
    }
}
