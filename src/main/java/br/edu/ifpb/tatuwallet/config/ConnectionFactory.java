package br.edu.ifpb.tatuwallet.config;

import br.edu.ifpb.tatuwallet.exception.PersistenciaException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Fábrica de conexões JDBC com o banco de dados PostgreSQL.
 * Lê DB_URL, DB_USER e DB_PASSWORD de propriedades de sistema ou variáveis de ambiente,
 * utilizando os padrões locais da porta 5433 (container Docker tatu-pg).
 */
public class ConnectionFactory {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5433/tatuwallet_aps";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "tatu123";

    private ConnectionFactory() {
    }

    public static Connection getConnection() {
        String url = resolverConfig("DB_URL", DEFAULT_URL);
        String user = resolverConfig("DB_USER", DEFAULT_USER);
        String password = resolverConfig("DB_PASSWORD", DEFAULT_PASSWORD);

        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new PersistenciaException("Erro ao abrir conexão JDBC com o banco: " + url, e);
        }
    }

    private static String resolverConfig(String chave, String padrao) {
        String prop = System.getProperty(chave);
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        String env = System.getenv(chave);
        if (env != null && !env.isBlank()) {
            return env;
        }
        return padrao;
    }
}
