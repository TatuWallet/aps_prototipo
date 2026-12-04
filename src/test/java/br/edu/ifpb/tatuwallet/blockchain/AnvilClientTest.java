package br.edu.ifpb.tatuwallet.blockchain;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AnvilClientTest {

    @Test
    void deveLancarAnvilIndisponivelQuandoPortaEstiverFechada() {
        AnvilClient offline = new AnvilClient("http://127.0.0.1:1");
        assertFalse(offline.estaDisponivel());
        assertThrows(AnvilIndisponivelException.class, offline::listarContas);
    }

    @Test
    void deveRejeitarEnderecoInvalidoSemChamarRede() {
        AnvilClient offline = new AnvilClient("http://127.0.0.1:1");
        String valido = "0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266";

        assertThrows(IllegalArgumentException.class, () -> offline.obterSaldoWei("endereco-invalido"));
        assertThrows(IllegalArgumentException.class, () -> offline.enviarTransacao(valido, "0x123", BigDecimal.ONE));
    }

    @Test
    void todasAsContasDoAnvilDevemTerSaldoPositivo() {
        AnvilClient client = new AnvilClient();
        Assumptions.assumeTrue(client.estaDisponivel(), "Anvil indisponível em " + client.getRpcUrl());

        List<String> contas = client.listarContas();
        assertFalse(contas.isEmpty());
        for (String conta : contas) {
            BigInteger saldoWei = client.obterSaldoWei(conta);
            assertTrue(saldoWei.compareTo(BigInteger.ZERO) > 0, "Saldo deveria ser positivo para " + conta);
        }
    }

    @Test
    void deveEnviarUmEthEntreContasEConfirmarRecibo() {
        AnvilClient client = new AnvilClient();
        assertEndpointAnvilDeTeste(client);
        Assumptions.assumeTrue(client.estaDisponivel(), "Anvil indisponível em " + client.getRpcUrl());

        List<String> contas = client.listarContas();
        assertTrue(contas.size() >= 2);
        String origem = contas.get(0);
        String destino = contas.get(1);

        BigDecimal saldoDestinoAntes = client.obterSaldoEth(destino);

        String hash = client.enviarTransacao(origem, destino, BigDecimal.ONE);
        assertNotNull(hash);
        assertEquals(66, hash.length());
        assertTrue(hash.startsWith("0x"));

        Optional<ReciboTransacao> reciboOpt = client.obterRecibo(hash);
        assertTrue(reciboOpt.isPresent());
        ReciboTransacao recibo = reciboOpt.get();
        assertEquals(hash, recibo.hash());
        assertEquals(StatusTransacao.CONFIRMADA, recibo.status());
        assertNotNull(recibo.numeroBloco());

        BigDecimal saldoDestinoDepois = client.obterSaldoEth(destino);
        assertEquals(0, saldoDestinoAntes.add(BigDecimal.ONE).compareTo(saldoDestinoDepois));
    }

    private static void assertEndpointAnvilDeTeste(AnvilClient client) {
        if (Boolean.getBoolean("tatuwallet.test")
                && client.getRpcUrl().equalsIgnoreCase("http://127.0.0.1:8545")) {
            fail("Teste blockchain de escrita não pode usar o Anvil de desenvolvimento: " + client.getRpcUrl());
        }
    }
}
