package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;
import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MenuCarteirasTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final SaldoDAO saldoDAO = new SaldoDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private final FavoritoDAO favoritoDAO = new FavoritoDAO();
    private final MovimentacaoFiatDAO movimentacaoFiatDAO = new MovimentacaoFiatDAO();
    private final UsuarioService usuarioService =
            new UsuarioService(usuarioDAO, carteiraDAO, favoritoDAO, movimentacaoFiatDAO);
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
        Usuario u = usuarioService.inserir("Menu " + prefixo, prefixo + "-" + s + "@tatu.edu.br");
        usuariosCriados.add(u.getId());
        return u;
    }

    private String novoEndereco() {
        String hex = (UUID.randomUUID().toString() + UUID.randomUUID().toString())
                .replace("-", "")
                .substring(0, 40);
        return "0x" + hex.toLowerCase(Locale.ROOT);
    }

    private int indiceUsuario(Long usuarioId) {
        List<Usuario> lista = usuarioService.listar();
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId().equals(usuarioId)) {
                return i + 1;
            }
        }
        throw new IllegalStateException("Usuário não encontrado na listagem: " + usuarioId);
    }

    private int indiceCarteira(CarteiraService service, Long carteiraId) {
        List<Carteira> lista = service.listar();
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId().equals(carteiraId)) {
                return i + 1;
            }
        }
        throw new IllegalStateException("Carteira não encontrada na listagem: " + carteiraId);
    }

    private AnvilClient anvilSimulado(List<String> contas) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] bytes = gson.toJson(Map.of("jsonrpc", "2.0", "id", 1, "result", contas))
                .getBytes(StandardCharsets.UTF_8);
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

    private String executarMenu(CarteiraService service, String entradas) {
        ByteArrayInputStream in = new ByteArrayInputStream(entradas.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
        new MenuCarteiras(service, usuarioService, new Console(in, out)).executar();
        return outBytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void deveCadastrarCarteiraCriadaSemSolicitarEnderecoEExibirAtribuido() throws IOException {
        Usuario usuario = criarUsuario("criada");
        String conta0 = novoEndereco();
        CarteiraService service = novoService(anvilSimulado(List.of(conta0)));
        int idxUser = indiceUsuario(usuario.getId());

        String saida = executarMenu(service, "1\n" + idxUser + "\n1\nMinha Anvil\n0\n");

        assertFalse(saida.contains("Endereço Ethereum (0x...):"));
        assertTrue(saida.contains("Carteira cadastrada com sucesso"));
        assertTrue(saida.contains(conta0));
        assertTrue(saida.contains("CRIADA"));
        assertTrue(saida.contains("Minha Anvil"));
        assertTrue(saida.contains(usuario.getNome()));

        List<Carteira> salvas = service.listarPorUsuario(usuario.getId());
        assertEquals(1, salvas.size());
        assertEquals(conta0, salvas.get(0).getEndereco());
        assertEquals(TipoCarteira.CRIADA, salvas.get(0).getTipo());
    }

    @Test
    void deveCadastrarCarteiraImportadaSolicitandoEnderecoMesmoSemAnvil() {
        Usuario usuario = criarUsuario("importada");
        String endereco = novoEndereco();
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));
        int idxUser = indiceUsuario(usuario.getId());

        String saida = executarMenu(service, "1\n" + idxUser + "\n2\n" + endereco + "\nExterna\n0\n");

        assertTrue(saida.contains("Endereço Ethereum (0x...):"));
        assertTrue(saida.contains("Carteira cadastrada com sucesso"));
        assertTrue(saida.contains(endereco));
        assertTrue(saida.contains("IMPORTADA"));

        List<Carteira> salvas = service.listarPorUsuario(usuario.getId());
        assertEquals(1, salvas.size());
        assertEquals(TipoCarteira.IMPORTADA, salvas.get(0).getTipo());
    }

    @Test
    void deveExibirErroCompreensivelQuandoAnvilIndisponivelOuPoolEsgotada() throws IOException {
        Usuario usuario = criarUsuario("erros-anvil");
        int idxUser = indiceUsuario(usuario.getId());

        CarteiraService offline = novoService(new AnvilClient("http://127.0.0.1:1"));
        String saidaOffline = executarMenu(offline, "1\n" + idxUser + "\n1\nOffline\n0\n");
        assertTrue(saidaOffline.contains("Nó Anvil indisponível"));
        assertFalse(saidaOffline.contains("Exception"));

        String conta0 = novoEndereco();
        CarteiraService esgotada = novoService(anvilSimulado(List.of(conta0)));
        esgotada.importarCarteira(usuario.getId(), conta0, "Ocupada");
        String saidaEsgotada = executarMenu(esgotada, "1\n" + idxUser + "\n1\nSegunda\n0\n");
        assertTrue(saidaEsgotada.contains("pool"));
        assertTrue(saidaEsgotada.contains("--accounts"));
    }

    @Test
    void deveTratarEnderecoDuplicadoEEntradasInvalidasSemQuebrarMenu() {
        Usuario usuario = criarUsuario("validacao");
        String endereco = novoEndereco();
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));
        service.importarCarteira(usuario.getId(), endereco, "Original");
        int idxUser = indiceUsuario(usuario.getId());

        String saidaDup = executarMenu(service, "1\n" + idxUser + "\n2\n" + endereco + "\nDup\n0\n");
        assertTrue(saidaDup.contains("Erro:"));
        assertTrue(saidaDup.contains("Endereço já cadastrado"));

        String saidaInvalida = executarMenu(service, "1\n" + idxUser + "\n9\n2\n0x123\nRuim\n0\n");
        assertTrue(saidaInvalida.contains("Opção inválida"));
        assertTrue(saidaInvalida.contains("Erro:"));
    }

    @Test
    void devePreservarListarAlterarERemoverCarteiras() {
        Usuario usuario = criarUsuario("crud");
        CarteiraService service = novoService(new AnvilClient("http://127.0.0.1:1"));
        Carteira c = service.importarCarteira(usuario.getId(), novoEndereco(), "Inicial");
        int idxCarteira = indiceCarteira(service, c.getId());

        String saidaListar = executarMenu(service, "2\n0\n");
        assertTrue(saidaListar.contains(c.getEndereco()));

        String saidaAlterar = executarMenu(service, "3\n" + idxCarteira + "\n1\nRenomeada\n0\n");
        assertTrue(saidaAlterar.contains("alterada com sucesso"));
        assertEquals("Renomeada", service.buscarPorId(c.getId()).getApelido());
        assertEquals(c.getEndereco(), service.buscarPorId(c.getId()).getEndereco());

        int idxAtual = indiceCarteira(service, c.getId());
        String saidaRemover = executarMenu(service, "4\n" + idxAtual + "\ns\n0\n");
        assertTrue(saidaRemover.contains("Carteira removida com sucesso."));
        assertTrue(service.listarPorUsuario(usuario.getId()).isEmpty());
    }
}
