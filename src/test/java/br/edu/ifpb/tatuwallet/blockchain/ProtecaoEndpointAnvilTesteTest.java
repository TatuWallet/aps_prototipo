package br.edu.ifpb.tatuwallet.blockchain;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProtecaoEndpointAnvilTesteTest {
    private static final String MARCADOR = "tatuwallet.test";
    private final String marcadorOriginal = System.getProperty(MARCADOR);

    @AfterEach
    void restaurarMarcador() {
        if (marcadorOriginal == null) System.clearProperty(MARCADOR);
        else System.setProperty(MARCADOR, marcadorOriginal);
    }

    @Test
    void permiteSomenteLoopbackDedicadoComMarcadorSurefire() {
        System.setProperty(MARCADOR, "true");
        assertDoesNotThrow(() -> AnvilClientTest.assertEndpointAnvilDeTeste(
                new AnvilClient("http://127.0.0.1:8546")));
    }

    @Test
    void rejeitaSemMarcadorDesenvolvimentoPortablePortasDesconhecidasERemotos() {
        System.clearProperty(MARCADOR);
        assertThrows(AssertionError.class, () -> AnvilClientTest.assertEndpointAnvilDeTeste(
                new AnvilClient("http://127.0.0.1:8546")));

        System.setProperty(MARCADOR, "true");
        for (String url : new String[]{
                "http://127.0.0.1:8545", "http://localhost:8545", "http://[::1]:8545",
                "http://127.0.0.1:18545", "http://127.0.0.1:9999", "http://example.org:8546",
                "https://127.0.0.1:8546"}) {
            assertThrows(AssertionError.class,
                    () -> AnvilClientTest.assertEndpointAnvilDeTeste(new AnvilClient(url)), url);
        }
        assertThrows(IllegalArgumentException.class, () -> new AnvilClient("http://bad host:8546"));
    }
}