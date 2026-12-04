package br.edu.ifpb.tatuwallet.model;

import br.edu.ifpb.tatuwallet.model.Transacao.Papel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TransacaoTest {

    private static final String ENDERECO_DESTINO = "0x" + "a".repeat(40);

    @Test
    void deveExigirEvidenciaParaIdentificarDestino() {
        Carteira origem = new Carteira(1L, null, null, null, null);
        Carteira destino = new Carteira(2L, ENDERECO_DESTINO, null, null, null);
        Carteira alheia = new Carteira(3L, "0x" + "b".repeat(40), null, null, null);
        Carteira semId = new Carteira(null, ENDERECO_DESTINO, null, null, null);
        Carteira semEndereco = new Carteira(4L, null, null, null, null);
        Transacao transacao = new Transacao(null, origem, ENDERECO_DESTINO, null, null, null, null);

        assertEquals(Papel.INDEFINIDO, transacao.identificarPapel(List.of(alheia, semId, semEndereco)));
        assertEquals(Papel.INDEFINIDO, transacao.identificarPapel(List.of()));

        transacao.setEnderecoDestino(null);
        assertEquals(Papel.INDEFINIDO, transacao.identificarPapel(List.of(destino)));
        assertEquals(Papel.ORIGEM, transacao.identificarPapel(List.of(origem)));

        transacao.setEnderecoDestino("endereco-invalido");
        destino.setEndereco("endereco-invalido");
        assertEquals(Papel.INDEFINIDO, transacao.identificarPapel(List.of(destino)));

        transacao.setEnderecoDestino(ENDERECO_DESTINO);
        destino.setEndereco(ENDERECO_DESTINO);
        transacao.setCarteiraOrigem(null);
        assertEquals(Papel.INDEFINIDO, transacao.identificarPapel(List.of(destino)));
    }
}
