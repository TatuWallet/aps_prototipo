package br.edu.ifpb.tatuwallet.config;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Properties;
import java.util.Set;

/**
 * Fábrica de conexões JDBC com o banco de dados PostgreSQL.
 * Utiliza a configuração imutável selecionada para o modo atual, sem criar conexões compartilhadas.
 */
public class ConnectionFactory {

    private ConnectionFactory() {
    }

    public static Connection getConnection() {
        return getConnectionConfigurada(ConfiguracaoAplicacao.carregar(), new Properties());
    }

    public static Connection getConnectionParaVerificacao() {
        Properties opcoes = new Properties();
        opcoes.setProperty("loginTimeout", "6");
        opcoes.setProperty("connectTimeout", "5");
        opcoes.setProperty("socketTimeout", "5");
        return getConnectionConfigurada(ConfiguracaoAplicacao.carregar(), opcoes);
    }

    private static Connection getConnectionConfigurada(ConfiguracaoAplicacao configuracao, Properties opcoes) {
        return getConnectionConfigurada(configuracao, opcoes, DriverManager::getConnection);
    }

    static Connection getConnectionConfigurada(ConfiguracaoAplicacao configuracao, Properties opcoes,
                                               ConnectionOpener connectionOpener) {
        String url = configuracao.getJdbcUrl();
        String user = configuracao.getUsuarioPostgres();
        String password = configuracao.getSenhaPostgres();
        validarCredenciais(configuracao, Boolean.getBoolean("tatuwallet.test"));

        try {
            opcoes.setProperty("user", user);
            opcoes.setProperty("password", password);
            return connectionOpener.open(url, opcoes);
        } catch (SQLException e) {
            throw new PersistenciaException(mensagemFalhaConexao(e));
        }
    }

    private static String mensagemFalhaConexao(SQLException erro) {
        StringBuilder diagnostico = new StringBuilder();
        Set<Throwable> visitadas = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> pendentes = new ArrayDeque<>();
        pendentes.add(erro);
        while (!pendentes.isEmpty()) {
            Throwable atual = pendentes.removeFirst();
            if (!visitadas.add(atual)) continue;
            if (atual instanceof SQLException sql) {
                String estado = sql.getSQLState();
                if (estado != null && estado.matches("[A-Z0-9]{5}")) {
                    if (!diagnostico.isEmpty()) diagnostico.append("; ");
                    diagnostico.append("SQLState ").append(estado);
                }
                int codigo = sql.getErrorCode();
                if (codigo != 0) {
                    if (!diagnostico.isEmpty() && !diagnostico.toString().endsWith(" ")) diagnostico.append(", ");
                    diagnostico.append("código ").append(codigo);
                }
                if (sql.getNextException() != null) pendentes.addLast(sql.getNextException());
            }
            if (atual.getCause() != null) pendentes.addLast(atual.getCause());
        }
        String detalhe = diagnostico.isEmpty() ? "" : " (" + diagnostico + ")";
        return "Falha ao conectar ao banco PostgreSQL" + detalhe
                + ". Verifique a disponibilidade do serviço e as configurações DB_URL, DB_USER e DB_PASSWORD.";
    }

    @FunctionalInterface
    interface ConnectionOpener {
        Connection open(String url, Properties opcoes) throws SQLException;
    }

    static void validarCredenciais(ConfiguracaoAplicacao configuracao, boolean teste) {
        String user = configuracao.getUsuarioPostgres();
        String password = configuracao.getSenhaPostgres();
        if (user == null || user.isBlank() || password == null || password.isBlank()) {
            if (teste) {
                throw new PersistenciaException(
                        "Os testes exigem DB_USER e TATUWALLET_TEST_DB_PASSWORD para conectar ao banco de testes.");
            }
            if (configuracao.getModo() == ModoExecucao.PORTABLE) {
                throw new PersistenciaException("DB_USER e DB_PASSWORD são obrigatórios no modo portable.");
            }
            throw new PersistenciaException(
                    "DB_PASSWORD não configurada. Defina a variável de ambiente DB_PASSWORD ou a propriedade Java -DDB_PASSWORD.");
        }
    }

}
