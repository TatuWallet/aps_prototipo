package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PrecoHistoricoDAO implements Dao<PrecoHistorico> {

    @Override
    public PrecoHistorico inserir(PrecoHistorico obj) {
        String sql = """
                INSERT INTO preco_historico (criptomoeda_id, preco, data_hora)
                VALUES (?, ?, COALESCE(?, now()))
                RETURNING id, data_hora
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCriptomoeda().getId());
            ps.setBigDecimal(2, obj.getPreco());
            JdbcSupport.setTimestampOrNull(ps, 3, obj.getDataHora());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                    obj.setDataHora(rs.getTimestamp("data_hora").toLocalDateTime());
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir preço histórico", e);
        }
    }

    @Override
    public List<PrecoHistorico> listar() {
        String sql = "SELECT id, criptomoeda_id, preco, data_hora FROM preco_historico ORDER BY data_hora ASC, id ASC";
        List<PrecoHistorico> precos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                precos.add(mapearBasico(rs));
            }
            return precos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar preços históricos", e);
        }
    }

    @Override
    public Optional<PrecoHistorico> buscarPorId(Long id) {
        String sql = "SELECT id, criptomoeda_id, preco, data_hora FROM preco_historico WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapearBasico(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar preço histórico por id", e);
        }
    }

    @Override
    public void atualizar(PrecoHistorico obj) {
        String sql = "UPDATE preco_historico SET criptomoeda_id = ?, preco = ?, data_hora = COALESCE(?, now()) WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCriptomoeda().getId());
            ps.setBigDecimal(2, obj.getPreco());
            JdbcSupport.setTimestampOrNull(ps, 3, obj.getDataHora());
            ps.setLong(4, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar preço histórico", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM preco_historico WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover preço histórico", e);
        }
    }

    public Optional<PrecoHistorico> buscarUltimaPorCriptomoeda(Long criptomoedaId) {
        String sql = """
                SELECT ph.id, ph.preco, ph.data_hora,
                       c.id AS c_id, c.simbolo AS c_simbolo, c.nome AS c_nome
                FROM preco_historico ph
                JOIN criptomoeda c ON c.id = ph.criptomoeda_id
                WHERE ph.criptomoeda_id = ?
                ORDER BY ph.data_hora DESC, ph.id DESC
                LIMIT 1
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, criptomoedaId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapearCompleto(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar última cotação por criptomoeda", e);
        }
    }

    public List<PrecoHistorico> listarUltimasPorCriptomoeda() {
        String sql = """
                SELECT DISTINCT ON (ph.criptomoeda_id) ph.id, ph.preco, ph.data_hora,
                       c.id AS c_id, c.simbolo AS c_simbolo, c.nome AS c_nome
                FROM preco_historico ph
                JOIN criptomoeda c ON c.id = ph.criptomoeda_id
                ORDER BY ph.criptomoeda_id, ph.data_hora DESC, ph.id DESC
                """;
        List<PrecoHistorico> precos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                precos.add(mapearCompleto(rs));
            }
            return precos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar as últimas cotações", e);
        }
    }

    public List<PrecoHistorico> listarFiltrado(Long criptomoedaId, LocalDateTime de, LocalDateTime ate) {
        StringBuilder sql = new StringBuilder("""
                SELECT ph.id, ph.preco, ph.data_hora,
                       c.id AS c_id, c.simbolo AS c_simbolo, c.nome AS c_nome
                FROM preco_historico ph
                JOIN criptomoeda c ON c.id = ph.criptomoeda_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();

        if (criptomoedaId != null) {
            sql.append(" AND ph.criptomoeda_id = ?");
            params.add(criptomoedaId);
        }
        if (de != null) {
            sql.append(" AND ph.data_hora >= ?");
            params.add(de);
        }
        if (ate != null) {
            sql.append(" AND ph.data_hora <= ?");
            params.add(ate);
        }
        sql.append(" ORDER BY ph.data_hora ASC, ph.id ASC");

        List<PrecoHistorico> precos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            JdbcSupport.bindParameters(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    precos.add(mapearCompleto(rs));
                }
            }
            return precos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar preços históricos filtrados", e);
        }
    }

    private PrecoHistorico mapearBasico(ResultSet rs) throws SQLException {
        Criptomoeda cripto = new Criptomoeda();
        cripto.setId(rs.getLong("criptomoeda_id"));

        Timestamp ts = rs.getTimestamp("data_hora");
        return new PrecoHistorico(
                rs.getLong("id"),
                cripto,
                rs.getBigDecimal("preco"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }

    private PrecoHistorico mapearCompleto(ResultSet rs) throws SQLException {
        Criptomoeda cripto = new Criptomoeda(
                rs.getLong("c_id"),
                rs.getString("c_simbolo"),
                rs.getString("c_nome")
        );

        Timestamp ts = rs.getTimestamp("data_hora");
        return new PrecoHistorico(
                rs.getLong("id"),
                cripto,
                rs.getBigDecimal("preco"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
