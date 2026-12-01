package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.exception.IntegridadeReferencialException;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Utilitários internos compartilhados pelos DAOs JDBC para tradução de exceções e binding seguro.
 */
final class JdbcSupport {

    private static final String SQLSTATE_UNIQUE_VIOLATION = "23505";
    private static final String SQLSTATE_FOREIGN_KEY_VIOLATION = "23503";

    private JdbcSupport() {
    }

    static PersistenciaException traduzirExcecao(String contexto, SQLException e) {
        String sqlState = e.getSQLState();
        if (SQLSTATE_UNIQUE_VIOLATION.equals(sqlState)) {
            return new RegistroDuplicadoException(contexto + ": registro duplicado.", e);
        }
        if (SQLSTATE_FOREIGN_KEY_VIOLATION.equals(sqlState)) {
            return new IntegridadeReferencialException(contexto + ": violação de integridade referencial.", e);
        }
        return new PersistenciaException(contexto + ": " + e.getMessage(), e);
    }

    static void setTimestampOrNull(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, Timestamp.valueOf(value));
        }
    }

    static void setStringOrNull(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    static void bindParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object param = params.get(i);
            if (param instanceof LocalDateTime ldt) {
                ps.setTimestamp(i + 1, Timestamp.valueOf(ldt));
            } else {
                ps.setObject(i + 1, param);
            }
        }
    }
}
