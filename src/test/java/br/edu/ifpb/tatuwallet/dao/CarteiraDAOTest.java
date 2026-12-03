package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.exception.IntegridadeReferencialException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CarteiraDAOTest {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CarteiraDAO carteiraDAO = new CarteiraDAO();
    private final List<Long> usuariosCriados = new ArrayList<>();

    @AfterEach
    void limpar() {
        for (Long id : usuariosCriados) {
            usuarioDAO.remover(id);
        }
        usuariosCriados.clear();
    }

    private Usuario criarUsuario() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = usuarioDAO.inserir(new Usuario(null, "Dono " + id, "dono-" + id + "@tatu.edu.br"));
        usuariosCriados.add(u.getId());
        return u;
    }

    @Test
    void deveExecutarCrudComEnderecoImutavelNoAtualizar() {
        Usuario usuario = criarUsuario();
        String enderecoOriginal = "0xAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
        Carteira c = carteiraDAO.inserir(new Carteira(null, enderecoOriginal, TipoCarteira.CRIADA, "Carteira 1", usuario));
        assertNotNull(c.getId());

        Optional<Carteira> buscada = carteiraDAO.buscarPorId(c.getId());
        assertTrue(buscada.isPresent());
        assertEquals(enderecoOriginal, buscada.get().getEndereco());
        assertEquals(usuario.getId(), buscada.get().getUsuario().getId());

        assertTrue(carteiraDAO.listar().stream().anyMatch(x -> x.getId().equals(c.getId())));

        c.setTipo(TipoCarteira.IMPORTADA);
        c.setApelido("Apelido Novo");
        c.setEndereco("0xBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB");
        carteiraDAO.atualizar(c);

        Carteira atualizada = carteiraDAO.buscarPorId(c.getId()).orElseThrow();
        assertEquals(TipoCarteira.IMPORTADA, atualizada.getTipo());
        assertEquals("Apelido Novo", atualizada.getApelido());
        assertEquals(enderecoOriginal, atualizada.getEndereco());

        carteiraDAO.remover(c.getId());
        assertTrue(carteiraDAO.buscarPorId(c.getId()).isEmpty());
    }

    @Test
    void deveListarPorUsuarioEBuscarPorEndereco() {
        Usuario u1 = criarUsuario();
        Usuario u2 = criarUsuario();

        String endereco = "0x1234567890123456789012345678901234567890";
        carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "U1", u1));
        carteiraDAO.inserir(new Carteira(null, "0x9999999999999999999999999999999999999999", TipoCarteira.IMPORTADA, "U2", u2));

        List<Carteira> doU1 = carteiraDAO.listarPorUsuario(u1.getId());
        assertEquals(1, doU1.size());
        assertEquals("U1", doU1.get(0).getApelido());

        assertTrue(carteiraDAO.buscarPorEndereco(u1.getId(), endereco.toLowerCase()).isPresent());
        assertTrue(carteiraDAO.buscarPorEndereco(u2.getId(), endereco).isEmpty());
    }

    @Test
    void deveLancarRegistroDuplicadoParaMesmoEnderecoNoMesmoUsuario() {
        Usuario u = criarUsuario();
        String endereco = "0x2222222222222222222222222222222222222222";
        carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "Primeira", u));

        Carteira repetida = new Carteira(null, endereco, TipoCarteira.IMPORTADA, "Segunda", u);
        assertThrows(RegistroDuplicadoException.class, () -> carteiraDAO.inserir(repetida));
    }

    @Test
    void deveInserirEnderecoNaoCadastradoEDetectarBuscaGlobalCaseInsensitive() {
        Usuario usuario = criarUsuario();
        String endereco = "0xabcdefabcdefabcdefabcdefabcdefabcdefabcd";

        Carteira inserida = carteiraDAO.inserir(
                new Carteira(null, endereco, TipoCarteira.CRIADA, "Nova", usuario));

        assertNotNull(inserida.getId());
        assertEquals(inserida.getId(), carteiraDAO.buscarPorEnderecoGlobal(endereco.toUpperCase()).orElseThrow().getId());
        assertTrue(carteiraDAO.buscarPorEnderecoGlobal("0x1111111111111111111111111111111111111111").isEmpty());
    }

    @Test
    void deveImpedirEnderecoGlobalmenteEntreUsuariosETiposComCapitalizacaoDiferente() {
        Usuario primeiroUsuario = criarUsuario();
        Usuario segundoUsuario = criarUsuario();
        String endereco = "0xabcdefabcdefabcdefabcdefabcdefabcdefabcd";
        carteiraDAO.inserir(new Carteira(null, endereco, TipoCarteira.CRIADA, "Criada", primeiroUsuario));

        assertThrows(RegistroDuplicadoException.class, () -> carteiraDAO.inserir(
                new Carteira(null, endereco.toUpperCase(), TipoCarteira.IMPORTADA, "Importada", segundoUsuario)));
        assertTrue(carteiraDAO.buscarPorEnderecoGlobal(endereco).isPresent());
    }

    @Test
    void devePermitirEnderecosDiferentesEManterConsultasPorUsuario() {
        Usuario primeiroUsuario = criarUsuario();
        Usuario segundoUsuario = criarUsuario();
        String endereco1 = "0x1111111111111111111111111111111111111111";
        String endereco2 = "0x2222222222222222222222222222222222222222";
        Carteira primeira = carteiraDAO.inserir(
                new Carteira(null, endereco1, TipoCarteira.CRIADA, "Primeira", primeiroUsuario));
        carteiraDAO.inserir(new Carteira(null, endereco2, TipoCarteira.IMPORTADA, "Segunda", segundoUsuario));

        assertEquals(1, carteiraDAO.listarPorUsuario(primeiroUsuario.getId()).size());
        assertEquals(primeira.getId(), carteiraDAO.buscarPorEndereco(primeiroUsuario.getId(), endereco1).orElseThrow().getId());
        assertTrue(carteiraDAO.buscarPorEnderecoGlobal(endereco2).isPresent());
    }

    @Test
    void deveLancarIntegridadeReferencialAoInserirCarteiraComUsuarioInexistente() {
        Usuario inexistente = new Usuario();
        inexistente.setId(999999999L);

        Carteira c = new Carteira(null, "0x3333333333333333333333333333333333333333", TipoCarteira.CRIADA, "Orfa", inexistente);
        assertThrows(IntegridadeReferencialException.class, () -> carteiraDAO.inserir(c));
    }
}
