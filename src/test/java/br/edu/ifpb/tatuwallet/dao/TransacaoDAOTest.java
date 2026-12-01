package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TransacaoDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            usuarioDAO.remover(id);
        }
        usuariosCriados.clear();
    }

    private Carteira criarCarteira(String endereco) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Tx " + s, "tx-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "TxWallet", u));
    }

    private String novoHash() {
        return "0x" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    @Test
    void deveExecutarCrudCompleto() {
        Carteira origem = criarCarteira("0x5555555555555555555555555555555555555555");
        String hash = novoHash();

        Transacao tx = transacaoDAO.inserir(new Transacao(
                null,
                origem,
                "0x6666666666666666666666666666666666666666",
                new BigDecimal("0.750000000000000000"),
                hash,
                null,
                null
        ));
        assertNotNull(tx.getId());
        assertEquals(StatusTransacao.PENDENTE, tx.getStatus());
        assertNotNull(tx.getDataHora());

        Transacao buscada = transacaoDAO.buscarPorId(tx.getId()).orElseThrow();
        assertEquals(hash, buscada.getHash());
        assertTrue(transacaoDAO.buscarPorHash(hash).isPresent());
        assertTrue(transacaoDAO.listar().stream().anyMatch(x -> x.getId().equals(tx.getId())));

        tx.setStatus(StatusTransacao.CONFIRMADA);
        tx.setValorEth(new BigDecimal("1.25"));
        transacaoDAO.atualizar(tx);

        Transacao atualizada = transacaoDAO.buscarPorId(tx.getId()).orElseThrow();
        assertEquals(StatusTransacao.CONFIRMADA, atualizada.getStatus());
        assertEquals(0, new BigDecimal("1.25").compareTo(atualizada.getValorEth()));

        transacaoDAO.remover(tx.getId());
        assertTrue(transacaoDAO.buscarPorId(tx.getId()).isEmpty());
    }

    @Test
    void deveListarPorCarteiraComoOrigemOuDestinoEAtualizarStatus() {
        Carteira c1 = criarCarteira("0x7777777777777777777777777777777777777777");
        Carteira c2 = criarCarteira("0x8888888888888888888888888888888888888888");

        Transacao enviada = transacaoDAO.inserir(new Transacao(
                null, c1, c2.getEndereco(), new BigDecimal("0.5"), novoHash(), StatusTransacao.PENDENTE, LocalDateTime.now().minusMinutes(5)
        ));
        Transacao recebida = transacaoDAO.inserir(new Transacao(
                null, c2, c1.getEndereco().toLowerCase(), new BigDecimal("0.2"), novoHash(), StatusTransacao.CONFIRMADA, LocalDateTime.now()
        ));

        List<Transacao> daC1 = transacaoDAO.listarPorCarteira(c1);
        assertEquals(2, daC1.size());
        assertEquals(enviada.getId(), daC1.get(0).getId());
        assertEquals(recebida.getId(), daC1.get(1).getId());

        assertTrue(transacaoDAO.listarPendentes().stream().anyMatch(t -> t.getId().equals(enviada.getId())));

        transacaoDAO.atualizarStatus(enviada.getId(), StatusTransacao.FALHA);
        assertEquals(StatusTransacao.FALHA, transacaoDAO.buscarPorId(enviada.getId()).orElseThrow().getStatus());
        assertFalse(transacaoDAO.listarPendentes().stream().anyMatch(t -> t.getId().equals(enviada.getId())));
    }
}
