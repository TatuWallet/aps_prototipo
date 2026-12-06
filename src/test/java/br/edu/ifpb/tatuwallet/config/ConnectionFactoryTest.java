package br.edu.ifpb.tatuwallet.config;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ConnectionFactoryTest {
    @Test void ausenciaDeSenhaDeDesenvolvimentoFalhaComInstrucaoSemAbrirConexao() {
        ConfiguracaoAplicacao configuracao = ConfiguracaoAplicacao.carregar(Map.of(), Map.of(), Path.of("."));

        PersistenciaException erro = assertThrows(PersistenciaException.class,
                () -> ConnectionFactory.validarCredenciais(configuracao, false));

        assertTrue(erro.getMessage().contains("DB_PASSWORD"));
        assertFalse(erro.getMessage().contains("tatuwallet_aps"));
    }

    @Test void ausenciaDeSenhaDeTesteIndicaVariavelExclusiva() {
        ConfiguracaoAplicacao configuracao = ConfiguracaoAplicacao.carregar(
                Map.of("tatuwallet.test", "true"), Map.of(), Path.of("."));

        PersistenciaException erro = assertThrows(PersistenciaException.class,
                () -> ConnectionFactory.validarCredenciais(configuracao, true));

        assertTrue(erro.getMessage().contains("TATUWALLET_TEST_DB_PASSWORD"));
        assertFalse(erro.getMessage().contains("DB_PASSWORD não configurada"));
    }

    @Test void credencialFornecidaPermitePassarValidacaoSemConexao() {
        ConfiguracaoAplicacao configuracao = ConfiguracaoAplicacao.carregar(
                Map.of("DB_PASSWORD", "segredo-sintetico"), Map.of(), Path.of("."));

        assertDoesNotThrow(() -> ConnectionFactory.validarCredenciais(configuracao, false));
    }

    @Test void falhaDeConexaoNaoExpoeUrlNemMensagensDaCadeiaDeExcecoes() {
        String senhaUrl = "url-password-synthetic";
        String tokenUrl = "url-token-synthetic";
        String senhaConfig = "config-password-synthetic";
        String tokenCausa = "cause-token-synthetic";
        String url = "jdbc:postgresql://usuario:url-user-synthetic@localhost:5433/tatuwallet_aps"
                + "?password=" + senhaUrl + "&token=" + tokenUrl;
        ConfiguracaoAplicacao configuracao = ConfiguracaoAplicacao.carregar(
                Map.of("DB_URL", url, "DB_USER", "usuario-sintetico", "DB_PASSWORD", senhaConfig),
                Map.of(), Path.of("."));
        SQLException original = new SQLException("Falha com " + url + " e " + senhaConfig, "08001", 17);
        original.setNextException(new SQLException("token=" + tokenUrl, "28P01", 28));
        original.initCause(new IllegalStateException("causa interna " + tokenCausa));

        PersistenciaException erro = assertThrows(PersistenciaException.class,
                () -> ConnectionFactory.getConnectionConfigurada(configuracao, new Properties(),
                        (jdbcUrl, opcoes) -> { throw original; }));

        String exibicao = erro.toString() + " " + java.util.Arrays.toString(erro.getStackTrace());
        assertTrue(erro.getMessage().contains("SQLState 08001"));
        assertTrue(erro.getMessage().contains("código 17"));
        assertTrue(erro.getMessage().contains("SQLState 28P01"));
        assertTrue(erro.getMessage().contains("código 28"));
        assertTrue(erro.getMessage().contains("DB_URL"));
        assertNull(erro.getCause(), "A exceção original pode conter a URL e segredos no texto ou na cadeia.");
        for (String segredo : new String[]{senhaUrl, tokenUrl, senhaConfig, tokenCausa, "url-user-synthetic"}) {
            assertFalse(exibicao.contains(segredo), "Segredo exposto: " + segredo);
        }
    }
}
