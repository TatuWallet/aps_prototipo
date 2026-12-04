package br.edu.ifpb.tatuwallet.config;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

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
        String url = configuracao.getJdbcUrl();
        String user = configuracao.getUsuarioPostgres();
        String password = configuracao.getSenhaPostgres();
        if (user == null || password == null) {
            throw new PersistenciaException("DB_USER e DB_PASSWORD são obrigatórios no modo portable.");
        }

        try {
            opcoes.setProperty("user", user);
            opcoes.setProperty("password", password);
            return DriverManager.getConnection(url, opcoes);
        } catch (SQLException e) {
            throw new PersistenciaException("Erro ao abrir conexão JDBC com o banco: " + url, e);
        }
    }

}
