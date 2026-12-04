package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CriptomoedaServiceTest {

    private final CriptomoedaDAO dao = new CriptomoedaDAO();
    private final CriptomoedaService service = new CriptomoedaService(dao);

    @Test
    void cadastraMoedaNormalizadaEImpedeSimboloDuplicado() {
        String codigo = java.util.UUID.randomUUID().toString().substring(0, 16);
        Criptomoeda nova = service.cadastrar(" " + codigo + " ", " Moeda de teste ");
        try {
            assertEquals(codigo.toUpperCase(java.util.Locale.ROOT), nova.getSimbolo());
            assertEquals("Moeda de teste", service.buscarPorSimbolo(codigo).getNome());
            assertThrows(RegistroDuplicadoException.class, () -> service.cadastrar(codigo, "Duplicada"));
            assertThrows(ValidacaoException.class, () -> service.cadastrar(" ", "Inválida"));
        } finally {
            dao.remover(nova.getId());
        }
    }

    @Test
    void deveBuscarPorSimboloExistente() {
        Criptomoeda eth = service.buscarPorSimbolo("ETH");
        assertEquals("ETH", eth.getSimbolo());
        assertEquals("Ethereum", eth.getNome());

        assertEquals("BTC", service.buscarPorSimbolo("btc").getSimbolo());
        assertEquals("USDT", service.buscarPorSimbolo("usdt").getSimbolo());
    }

    @Test
    void deveLancarRegistroNaoEncontradoParaSimboloInexistente() {
        assertThrows(RegistroNaoEncontradoException.class, () -> service.buscarPorSimbolo("XRP"));
        assertThrows(ValidacaoException.class, () -> service.buscarPorSimbolo(null));
        assertThrows(ValidacaoException.class, () -> service.buscarPorSimbolo("   "));
    }

    @Test
    void deveListarCriptomoedasDoSeed() {
        var simbolos = service.listar().stream().map(Criptomoeda::getSimbolo).toList();
        assertTrue(simbolos.contains("ETH"));
        assertTrue(simbolos.contains("BTC"));
        assertTrue(simbolos.contains("USDT"));
    }
}
