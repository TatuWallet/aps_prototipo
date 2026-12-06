package br.edu.ifpb.tatuwallet.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfiguracaoAplicacaoTest {
    private Map<String, Object> props(String... pares) {
        Map<String, Object> resultado = new HashMap<>();
        for (int i = 0; i < pares.length; i += 2) resultado.put(pares[i], pares[i + 1]);
        return resultado;
    }

    private ConfiguracaoAplicacao carregar(Map<?, ?> props, Map<String, String> env) {
        return ConfiguracaoAplicacao.carregar(props, env, Path.of("C:/workspace com espaço"));
    }

    @Test void imagemEmpacotadaExigeInicializadorComServicosValidados() {
        var imagem = Map.of("tatuwallet.packaged", "true");
        assertThrows(IllegalArgumentException.class, () -> carregar(imagem, Map.of()));
        assertTrue(ConfiguracaoAplicacao.exigeInicializadorPortatil(imagem, Map.of("TATUWALLET_MODE", "portable")));
        assertTrue(ConfiguracaoAplicacao.exigeInicializadorPortatil(imagem, Map.of("TATUWALLET_SERVICES_READY", "1")));
        assertEquals(ModoExecucao.PORTABLE, carregar(imagem, Map.of(
                "TATUWALLET_MODE", "portable", "TATUWALLET_SERVICES_READY", "1",
                "TATUWALLET_DATA_DIR", "C:/dados portáteis", "DB_USER", "app", "DB_PASSWORD", "descartavel")).getModo());
    }

    @Test void desenvolvimentoMantemEndpointsSemSenhaEmbutida() {
        ConfiguracaoAplicacao c = carregar(Map.of(), Map.of());
        assertEquals(ModoExecucao.DEVELOPMENT, c.getModo());
        assertEquals("jdbc:postgresql://localhost:5433/tatuwallet_aps", c.getJdbcUrl());
        assertEquals("postgres", c.getUsuarioPostgres());
        assertNull(c.getSenhaPostgres());
        assertEquals("http://127.0.0.1:8545", c.getAnvilUrl());
        assertEquals(Path.of("C:/workspace com espaço"), c.getDiretorioBase());
    }

    @Test void precedenciaPropriedadeSistemaSobreVariavelDeAmbiente() {
        ConfiguracaoAplicacao c = carregar(props("TATUWALLET_MODE", "development", "DB_URL", "jdbc:propriedade",
                "DB_USER", "prop", "DB_PASSWORD", "segredo-prop", "ANVIL_URL", "http://prop:1"),
                Map.of("TATUWALLET_MODE", "portable", "DB_URL", "jdbc:env", "DB_USER", "env",
                        "DB_PASSWORD", "segredo-env", "ANVIL_URL", "http://env:2"));
        assertEquals("jdbc:propriedade", c.getJdbcUrl());
        assertEquals("prop", c.getUsuarioPostgres());
        assertEquals("segredo-prop", c.getSenhaPostgres());
        assertEquals("http://prop:1", c.getAnvilUrl());
    }

    @Test void desenvolvimentoAceitaSenhaFornecidaSomentePeloAmbiente() {
        ConfiguracaoAplicacao c = carregar(Map.of(), Map.of("DB_PASSWORD", "senha-de-teste"));
        assertEquals("senha-de-teste", c.getSenhaPostgres());
    }

    @Test void portableUsaPadroesLocaisEPathsSemCriarDiretorios() {
        ConfiguracaoAplicacao c = carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "portable-user",
                "DB_PASSWORD", "portable-secret"), Map.of("LOCALAPPDATA", "C:/Users/Ána/AppData/Local"));
        assertEquals("jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable", c.getJdbcUrl());
        assertEquals("http://127.0.0.1:18545", c.getAnvilUrl());
        assertEquals(Path.of("C:/Users/Ána/AppData/Local/TatuWallet"), c.getDiretorioBase());
        assertEquals(c.getDiretorioBase().resolve("data/postgres"), c.getDiretorioPostgres());
    }

    @Test void portableUsaXdgNoLinuxEFallbackNoHome() {
        String linuxHome = Path.of("").getFileSystem().getSeparator().equals("\\")
                ? "C:/home/ana" : "/home/ana";
        ConfiguracaoAplicacao xdg = carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "u",
                "DB_PASSWORD", "s"), Map.of("XDG_DATA_HOME", linuxHome + "/Dados locais"));
        assertEquals(Path.of(linuxHome + "/Dados locais/tatuwallet"), xdg.getDiretorioBase());

        ConfiguracaoAplicacao home = carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "u",
                "DB_PASSWORD", "s"), Map.of("HOME", linuxHome));
        assertEquals(Path.of(linuxHome + "/.local/share/tatuwallet"), home.getDiretorioBase());
    }

    @Test void portableRejeitaXdgRelativo() {
        assertThrows(IllegalArgumentException.class, () -> carregar(props("TATUWALLET_MODE", "portable",
                "DB_USER", "u", "DB_PASSWORD", "s"), Map.of("XDG_DATA_HOME", "dados")));
    }

    @Test void rejeitaModoInvalidoEPortableSemCredenciaisOuComFallbackDeDesenvolvimento() {
        assertThrows(IllegalArgumentException.class,
                () -> carregar(props("TATUWALLET_MODE", "prod"), Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> carregar(props("TATUWALLET_MODE", "portable"), Map.of("LOCALAPPDATA", "C:/local")));
        assertThrows(IllegalArgumentException.class,
                () -> carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "u", "DB_PASSWORD", "s",
                        "ANVIL_URL", "http://localhost:8545"), Map.of("LOCALAPPDATA", "C:/local")));
    }

    @Test void portableExigeDiretorioExplicitoSeLocalAppDataAusenteEToStringNaoExpoeSenha() {
        assertThrows(IllegalArgumentException.class,
                () -> carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "u", "DB_PASSWORD", "s"), Map.of()));
        ConfiguracaoAplicacao c = carregar(props("DB_PASSWORD", "senha-nao-exibir"), Map.of());
        assertFalse(c.toString().contains("senha-nao-exibir"));
    }

    @Test void portableRejeitaUrlRemotaEPortasDeDesenvolvimentoOuTeste() {
        Map<String, String> env = Map.of("LOCALAPPDATA", "C:/local");
        assertThrows(IllegalArgumentException.class, () -> carregar(props("TATUWALLET_MODE", "portable",
                "DB_USER", "u", "DB_PASSWORD", "s", "ANVIL_URL", "http://example.org:18545"), env));
        assertThrows(IllegalArgumentException.class, () -> carregar(props("TATUWALLET_MODE", "portable",
                "DB_USER", "u", "DB_PASSWORD", "s", "ANVIL_URL", "http://[::1]:8546"), env));
        assertThrows(IllegalArgumentException.class, () -> carregar(props("TATUWALLET_MODE", "portable",
                "DB_USER", "u", "DB_PASSWORD", "s", "DB_URL", "jdbc:postgresql://db.example:5432/wallet",
                "ANVIL_URL", "http://127.0.0.1:18545"), env));
    }

    @Test void configuracoesPersistenciaEBlockchainSaoResolvidasCoerentementeParaModo() {
        ConfiguracaoAplicacao dev = carregar(Map.of(), Map.of());
        ConfiguracaoAplicacao portable = carregar(props("TATUWALLET_MODE", "portable", "DB_USER", "u",
                "DB_PASSWORD", "s"), Map.of("LOCALAPPDATA", "C:/local"));
        assertTrue(dev.getJdbcUrl().contains("tatuwallet_aps"));
        assertEquals("http://127.0.0.1:8545", dev.getAnvilUrl());
        assertEquals("jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable", portable.getJdbcUrl());
        assertEquals("http://127.0.0.1:18545", portable.getAnvilUrl());
        assertFalse(portable.getJdbcUrl().contains("tatuwallet_aps"));
        assertFalse(portable.getJdbcUrl().contains("tatuwallet_test"));
    }
}
