package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SaldoDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final SaldoDAO saldoDAO = new SaldoDAO();
    private final List<Long> usuariosCriados = new ArrayList<>();
    private int sequenciaCarteira;

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            usuarioDAO.remover(id);
        }
        usuariosCriados.clear();
    }

    private Carteira criarCarteira() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Saldo " + s, "saldo-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        String endereco = "0x" + String.format("%040x", ++sequenciaCarteira);
        return carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "Main", u));
    }

    @Test
    void deveExecutarCrudCompleto() {
        Carteira c = criarCarteira();
        Saldo s = saldoDAO.inserir(new Saldo(null, c, null, new BigDecimal("1.500000000000000000"), null));
        assertNotNull(s.getId());
        assertEquals("ETH", s.getAtivo());
        assertNotNull(s.getDataHora());

        Saldo buscado = saldoDAO.buscarPorId(s.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("1.5").compareTo(buscado.getValorEth()));

        assertTrue(saldoDAO.listar().stream().anyMatch(x -> x.getId().equals(s.getId())));

        s.setAtivo("USDT");
        s.setValorEth(new BigDecimal("100.250000000000000000"));
        saldoDAO.atualizar(s);

        Saldo atualizado = saldoDAO.buscarPorId(s.getId()).orElseThrow();
        assertEquals("USDT", atualizado.getAtivo());
        assertEquals(0, new BigDecimal("100.25").compareTo(atualizado.getValorEth()));

        saldoDAO.remover(s.getId());
        assertTrue(saldoDAO.buscarPorId(s.getId()).isEmpty());
    }

    @Test
    void deveListarFiltradoEmOrdemCronologica() {
        Carteira c1 = criarCarteira();
        Carteira c2 = criarCarteira();

        LocalDateTime t1 = LocalDateTime.of(2026, 1, 10, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 1, 11, 10, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 1, 12, 10, 0);

        saldoDAO.inserir(new Saldo(null, c1, "ETH", new BigDecimal("3.0"), t3));
        saldoDAO.inserir(new Saldo(null, c1, "ETH", new BigDecimal("1.0"), t1));
        saldoDAO.inserir(new Saldo(null, c1, "BTC", new BigDecimal("0.5"), t2));
        saldoDAO.inserir(new Saldo(null, c2, "ETH", new BigDecimal("9.0"), t2));

        List<Saldo> ethC1 = saldoDAO.listarFiltrado(c1.getId(), "ETH", null, null);
        assertEquals(2, ethC1.size());
        assertEquals(0, new BigDecimal("1.0").compareTo(ethC1.get(0).getValorEth()));
        assertEquals(0, new BigDecimal("3.0").compareTo(ethC1.get(1).getValorEth()));

        List<Saldo> janela = saldoDAO.listarFiltrado(c1.getId(), null, t2, t3);
        assertEquals(2, janela.size());
        assertEquals("BTC", janela.get(0).getAtivo());
        assertEquals("ETH", janela.get(1).getAtivo());
    }
}
