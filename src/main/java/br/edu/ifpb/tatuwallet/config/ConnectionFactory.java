package br.edu.ifpb.tatuwallet.config;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Fábrica de conexões JDBC com o banco de dados PostgreSQL.
 * Utiliza a configuração imutável selecionada para o modo atual, sem criar conexões compartilhadas.
 */
public class ConnectionFactory {

    private ConnectionFactory() {
    }

    public static Connection getConnection() {
        return getConnectionConfigurada(ConfiguracaoAplicacao.carregar());
    }

    private static Connection getConnectionConfigurada(ConfiguracaoAplicacao configuracao) {
        String url = configuracao.getJdbcUrl();
        String user = configuracao.getUsuarioPostgres();
        String password = configuracao.getSenhaPostgres();
        if (user == null || password == null) {
            throw new PersistenciaException("DB_USER e DB_PASSWORD são obrigatórios no modo portable.");
        }

        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new PersistenciaException("Erro ao abrir conexão JDBC com o banco: " + url, e);
        }
    }

}
