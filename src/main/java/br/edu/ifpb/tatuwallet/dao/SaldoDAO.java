package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SaldoDAO implements Dao<Saldo> {

    @Override
    public Saldo inserir(Saldo obj) {
        String sql = """
                INSERT INTO saldo (carteira_id, ativo, valor_eth, data_hora)
                VALUES (?, COALESCE(?, 'ETH'), ?, COALESCE(?, now()))
                RETURNING id, ativo, data_hora
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCarteira().getId());
            JdbcSupport.setStringOrNull(ps, 2, obj.getAtivo());
            ps.setBigDecimal(3, obj.getValorEth());
            JdbcSupport.setTimestampOrNull(ps, 4, obj.getDataHora());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                    obj.setAtivo(rs.getString("ativo"));
                    obj.setDataHora(rs.getTimestamp("data_hora").toLocalDateTime());
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir saldo", e);
        }
    }

    @Override
    public List<Saldo> listar() {
        String sql = "SELECT id, carteira_id, ativo, valor_eth, data_hora FROM saldo ORDER BY data_hora ASC, id ASC";
        List<Saldo> saldos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                saldos.add(mapear(rs));
            }
            return saldos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar saldos", e);
        }
    }

    @Override
    public Optional<Saldo> buscarPorId(Long id) {
        String sql = "SELECT id, carteira_id, ativo, valor_eth, data_hora FROM saldo WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar saldo por id", e);
        }
    }

    @Override
    public void atualizar(Saldo obj) {
        String sql = "UPDATE saldo SET carteira_id = ?, ativo = COALESCE(?, 'ETH'), valor_eth = ?, data_hora = COALESCE(?, now()) WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCarteira().getId());
            JdbcSupport.setStringOrNull(ps, 2, obj.getAtivo());
            ps.setBigDecimal(3, obj.getValorEth());
            JdbcSupport.setTimestampOrNull(ps, 4, obj.getDataHora());
            ps.setLong(5, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar saldo", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM saldo WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover saldo", e);
        }
    }

    public List<Saldo> listarFiltrado(Long carteiraId, String ativo, LocalDateTime de, LocalDateTime ate) {
        StringBuilder sql = new StringBuilder("SELECT id, carteira_id, ativo, valor_eth, data_hora FROM saldo WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (carteiraId != null) {
            sql.append(" AND carteira_id = ?");
            params.add(carteiraId);
        }
        if (ativo != null) {
            sql.append(" AND ativo = ?");
            params.add(ativo);
        }
        if (de != null) {
            sql.append(" AND data_hora >= ?");
            params.add(de);
        }
        if (ate != null) {
            sql.append(" AND data_hora <= ?");
            params.add(ate);
        }
        sql.append(" ORDER BY data_hora ASC, id ASC");

        List<Saldo> saldos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            JdbcSupport.bindParameters(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    saldos.add(mapear(rs));
                }
            }
            return saldos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar saldos filtrados", e);
        }
    }

    public long contarPorCarteira(Long carteiraId) {
        String sql = "SELECT COUNT(*) FROM saldo WHERE carteira_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, carteiraId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao contar saldos por carteira", e);
        }
    }

    private Saldo mapear(ResultSet rs) throws SQLException {
        Carteira carteira = new Carteira();
        carteira.setId(rs.getLong("carteira_id"));

        Timestamp ts = rs.getTimestamp("data_hora");
        return new Saldo(
                rs.getLong("id"),
                carteira,
                rs.getString("ativo"),
                rs.getBigDecimal("valor_eth"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
