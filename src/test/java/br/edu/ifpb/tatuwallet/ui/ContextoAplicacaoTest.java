package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Usuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContextoAplicacaoTest {
    @Test void deveEntrarTrocarContaESairDaSessao() {
        ContextoAplicacao contexto = new ContextoAplicacao();
        Usuario primeira = new Usuario(1L, "Ana", "ana@example.com");
        Usuario segunda = new Usuario(2L, "Bia", "bia@example.com");
        assertNull(contexto.getUsuarioAtivo());
        contexto.entrar(primeira);
        assertEquals(primeira, contexto.getUsuarioAtivo());
        contexto.trocarConta(segunda);
        assertEquals(segunda, contexto.getUsuarioAtivo());
        contexto.sair();
        assertNull(contexto.getUsuarioAtivo());
    }

    @Test void naoPermiteEntrarComUsuarioSemId() {
        ContextoAplicacao contexto = new ContextoAplicacao();
        assertThrows(IllegalArgumentException.class, () -> contexto.entrar(new Usuario(null, "Ana", "ana@example.com")));
    }
}