package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CriptomoedaDAOTest {

    private final CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
    private final List<Long> criptosCriadas = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : criptosCriadas) {
            criptomoedaDAO.remover(id);
        }
        criptosCriadas.clear();
    }

    @Test
    void deveExecutarCrudCompleto() {
        String simbolo = "T" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Criptomoeda criada = criptomoedaDAO.inserir(new Criptomoeda(null, simbolo, "Token Teste"));
        criptosCriadas.add(criada.getId());

        assertNotNull(criada.getId());
        assertTrue(criptomoedaDAO.buscarPorId(criada.getId()).isPresent());
        assertTrue(criptomoedaDAO.listar().stream().anyMatch(c -> c.getId().equals(criada.getId())));

        String novoSimbolo = simbolo + "2";
        criada.setSimbolo(novoSimbolo);
        criada.setNome("Token Atualizado");
        criptomoedaDAO.atualizar(criada);

        Criptomoeda atualizada = criptomoedaDAO.buscarPorId(criada.getId()).orElseThrow();
        assertEquals(novoSimbolo, atualizada.getSimbolo());
        assertEquals("Token Atualizado", atualizada.getNome());

        criptomoedaDAO.remover(criada.getId());
        assertTrue(criptomoedaDAO.buscarPorId(criada.getId()).isEmpty());
    }

    @Test
    void deveBuscarPorSimbolo() {
        Criptomoeda eth = criptomoedaDAO.buscarPorSimbolo("eth").orElseThrow();
        assertEquals("ETH", eth.getSimbolo());
        assertEquals("Ethereum", eth.getNome());

        assertTrue(criptomoedaDAO.buscarPorSimbolo("NAO_EXISTE").isEmpty());
    }
}
