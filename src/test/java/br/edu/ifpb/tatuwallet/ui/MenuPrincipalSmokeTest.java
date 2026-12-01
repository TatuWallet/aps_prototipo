package br.edu.ifpb.tatuwallet.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de fumaça: injeta a entrada "0" (sair), verifica que o programa inicia, mostra o título
 * e termina sem exceção. Usa o banco tatuwallet_test via a configuração do surefire.
 */
class MenuPrincipalSmokeTest {

    @Test
    void deveIniciarMostrarTituloETerminarSemExcecao() {
        InputStream entrada = new ByteArrayInputStream("0\n".getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        PrintStream saidaStream = new PrintStream(saida, true, StandardCharsets.UTF_8);

        MenuPrincipal menu = new MenuPrincipal(entrada, saidaStream);

        assertDoesNotThrow(menu::executar);

        String texto = saida.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("=== Tatu Wallet ==="), "O título deve aparecer na saída");
    }
}
