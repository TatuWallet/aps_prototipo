package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.TransacaoService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MenuTransacoesTest {

    @Test
    void deveExibirPapeisDistintosParaAMesmaTransferenciaConfirmada() throws Exception {
        UsuarioDAO usuarioDAO = new UsuarioDAO();
        CarteiraDAO carteiraDAO = new CarteiraDAO();
        TransacaoDAO transacaoDAO = new TransacaoDAO();
        AnvilClient anvil = new AnvilClient();
        assertTrue(Boolean.getBoolean("tatuwallet.test"));
        assertEquals("http://127.0.0.1:8546", System.getProperty("ANVIL_URL"));
        TransacaoService transacoes = new TransacaoService(carteiraDAO, transacaoDAO, anvil);
        CarteiraService carteiras = new CarteiraService(carteiraDAO, usuarioDAO, new SaldoDAO(), transacaoDAO, anvil);

        List<String> contas = anvil.listarContas();
        Usuario usuario = usuarioDAO.inserir(new Usuario(null, "Histórico", UUID.randomUUID() + "@tatu.edu.br"));
        try {
            Carteira origem = carteiraDAO.inserir(new Carteira(null, contas.get(0), TipoCarteira.CRIADA, "Origem", usuario));
            Carteira destino = carteiraDAO.inserir(new Carteira(null, contas.get(1), TipoCarteira.CRIADA, "Destino", usuario));
            Transacao enviada = transacoes.enviar(origem.getId(), destino.getEndereco(), new BigDecimal("0.0123"));
            assertEquals("CONFIRMADA", enviada.getStatus().name());
            assertEquals(66, enviada.getHash().length());

            List<Carteira> opcoes = carteiras.listar();
            assertLinhaHistorico(transacoes, carteiras, opcoes.indexOf(origem) + 1, enviada, "ORIGEM");
            assertLinhaHistorico(transacoes, carteiras, opcoes.indexOf(destino) + 1, enviada, "DESTINO");
        } finally {
            usuarioDAO.remover(usuario.getId());
        }
    }

    private void assertLinhaHistorico(TransacaoService transacoes, CarteiraService carteiras, int opcao,
                                      Transacao enviada, String papel) {
        String entradas = "2\n" + opcao + "\n0\n";
        ByteArrayInputStream in = new ByteArrayInputStream(entradas.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new MenuTransacoes(transacoes, carteiras, new Console(in, out)).executar();

        String[] colunas = bytes.toString(StandardCharsets.UTF_8).lines()
                .map(linha -> linha.strip().split("\\s*\\|\\s*"))
                .filter(c -> c.length == 6 && enviada.getId().toString().equals(c[0]))
                .findFirst().orElseThrow();
        assertEquals(UiUtils.abreviarHash(enviada.getHash()), colunas[1]);
        assertEquals("0.0123", colunas[2]);
        assertEquals("CONFIRMADA", colunas[4]);
        assertEquals(papel, colunas[5]);
    }
}
