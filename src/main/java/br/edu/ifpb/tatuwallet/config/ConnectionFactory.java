package br.edu.ifpb.tatuwallet.config;

import java.sql.Connection;

/**
 * Fábrica de conexões JDBC com o banco de dados PostgreSQL.
 */
public class ConnectionFactory {

    private ConnectionFactory() {
    }

    public static Connection getConnection() {
        throw new UnsupportedOperationException("Conexão com o banco ainda não implementada.");
    }
}
