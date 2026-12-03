package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CarteiraServiceTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final SaldoDAO saldoDAO = new SaldoDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();

    private final CarteiraService service = new CarteiraService(
            carteiraDAO, usuarioDAO, saldoDAO, transacaoDAO, new AnvilClient("http://127.0.0.1:1"));
    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            if (usuarioDAO.buscarPorId(id).isPresent()) {
                usuarioDAO.remover(id);
            }
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario(String prefixo) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "User " + prefixo, prefixo + "-" + s + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveRejeitarEnderecoMalformadoEUsuarioInexistente() {
        Usuario u = criarUsuario("valid");
        assertThrows(ValidacaoException.class, () -> service.inserir(u.getId(), "0x123", TipoCarteira.CRIADA, "Ruim"));
        assertThrows(ValidacaoException.class, () -> service.inserir(u.getId(), null, TipoCarteira.CRIADA, "Nula"));

        assertThrows(RegistroNaoEncontradoException.class, () -> service.inserir(
                999999999L,
                "0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266",
                TipoCarteira.CRIADA,
                "SemDono"
        ));
    }

    @Test
    void deveSalvarEnderecoEmMinusculasEImpedirMesmoEnderecoEmUsuariosDiferentes() {
        Usuario u1 = criarUsuario("u1");
        Usuario u2 = criarUsuario("u2");

        String enderecoMisto = "0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266";
        String enderecoMinusculo = enderecoMisto.toLowerCase();

        Carteira c1 = service.inserir(u1.getId(), enderecoMisto, TipoCarteira.CRIADA, " Principal ");
        assertEquals(enderecoMinusculo, c1.getEndereco());
        assertEquals("Principal", c1.getApelido());

        assertThrows(RegistroDuplicadoException.class, () -> service.inserir(u1.getId(), enderecoMinusculo, TipoCarteira.IMPORTADA, "Dup"));

        assertThrows(RegistroDuplicadoException.class,
                () -> service.inserir(u2.getId(), enderecoMisto, TipoCarteira.IMPORTADA, "Compartilhada"));
        assertEquals(1, service.listarPorUsuario(u1.getId()).size());
        assertTrue(service.listarPorUsuario(u2.getId()).isEmpty());
    }

    @Test
    void alterarNaoDeveMudarOEndereco() {
        Usuario u = criarUsuario("alterar");
        String endereco = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        Carteira criada = service.inserir(u.getId(), endereco, TipoCarteira.CRIADA, "Antigo");

        Carteira alterada = service.alterar(criada.getId(), TipoCarteira.IMPORTADA, "Novo Apelido");
        assertEquals(TipoCarteira.IMPORTADA, alterada.getTipo());
        assertEquals("Novo Apelido", alterada.getApelido());
        assertEquals(endereco, alterada.getEndereco());

        Carteira doBanco = service.buscarPorId(criada.getId());
        assertEquals(TipoCarteira.IMPORTADA, doBanco.getTipo());
        assertEquals("Novo Apelido", doBanco.getApelido());
        assertEquals(endereco, doBanco.getEndereco());
    }

    @Test
    void deveRetornarContagensCorretasDeVinculos() {
        Usuario u = criarUsuario("vinc");
        Carteira origem = service.inserir(u.getId(), "0x3333333333333333333333333333333333333333", TipoCarteira.CRIADA, "Origem");
        Carteira outra = service.inserir(u.getId(), "0x4444444444444444444444444444444444444444", TipoCarteira.IMPORTADA, "Outra");

        saldoDAO.inserir(new Saldo(null, origem, "ETH", new BigDecimal("2.0"), null));
        saldoDAO.inserir(new Saldo(null, origem, "ETH", new BigDecimal("1.5"), null));

        String hash1 = "0x" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        String hash2 = "0x" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        transacaoDAO.inserir(new Transacao(null, origem, outra.getEndereco(), new BigDecimal("0.5"), hash1, StatusTransacao.CONFIRMADA, null));
        // Transação recebida pela carteira 'origem' (não deve entrar na contagem de origem)
        transacaoDAO.inserir(new Transacao(null, outra, origem.getEndereco(), new BigDecimal("0.2"), hash2, StatusTransacao.CONFIRMADA, null));

        VinculosCarteira vinculos = service.vinculos(origem.getId());
        assertEquals(2L, vinculos.snapshots());
        assertEquals(1L, vinculos.transacoes());

        service.remover(origem.getId());
        assertThrows(RegistroNaoEncontradoException.class, () -> service.buscarPorId(origem.getId()));
    }
}
