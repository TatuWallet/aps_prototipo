package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MovimentacaoFiatDAO implements Dao<MovimentacaoFiat> {

    @Override
    public MovimentacaoFiat inserir(MovimentacaoFiat obj) {
        String sql = """
                INSERT INTO movimentacao_fiat (usuario_id, valor, natureza, data_hora)
                VALUES (?, ?, ?, COALESCE(?, now()))
                RETURNING id, data_hora
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getUsuario().getId());
            ps.setBigDecimal(2, obj.getValor());
            ps.setString(3, obj.getNatureza().name());
            JdbcSupport.setTimestampOrNull(ps, 4, obj.getDataHora());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                    obj.setDataHora(rs.getTimestamp("data_hora").toLocalDateTime());
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir movimentação fiat", e);
        }
    }

    @Override
    public List<MovimentacaoFiat> listar() {
        String sql = "SELECT id, usuario_id, valor, natureza, data_hora FROM movimentacao_fiat ORDER BY data_hora ASC, id ASC";
        List<MovimentacaoFiat> movimentacoes = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                movimentacoes.add(mapear(rs));
            }
            return movimentacoes;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar movimentações fiat", e);
        }
    }

    @Override
    public Optional<MovimentacaoFiat> buscarPorId(Long id) {
        String sql = "SELECT id, usuario_id, valor, natureza, data_hora FROM movimentacao_fiat WHERE id = ?";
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
            throw JdbcSupport.traduzirExcecao("Erro ao buscar movimentação fiat por id", e);
        }
    }

    @Override
    public void atualizar(MovimentacaoFiat obj) {
        String sql = "UPDATE movimentacao_fiat SET usuario_id = ?, valor = ?, natureza = ?, data_hora = COALESCE(?, now()) WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getUsuario().getId());
            ps.setBigDecimal(2, obj.getValor());
            ps.setString(3, obj.getNatureza().name());
            JdbcSupport.setTimestampOrNull(ps, 4, obj.getDataHora());
            ps.setLong(5, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar movimentação fiat", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM movimentacao_fiat WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover movimentação fiat", e);
        }
    }

    public List<MovimentacaoFiat> listarFiltrado(Long usuarioId, NaturezaMovimentacao natureza, LocalDateTime de, LocalDateTime ate) {
        StringBuilder sql = new StringBuilder("SELECT id, usuario_id, valor, natureza, data_hora FROM movimentacao_fiat WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (usuarioId != null) {
            sql.append(" AND usuario_id = ?");
            params.add(usuarioId);
        }
        if (natureza != null) {
            sql.append(" AND natureza = ?");
            params.add(natureza.name());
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

        List<MovimentacaoFiat> movimentacoes = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            JdbcSupport.bindParameters(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    movimentacoes.add(mapear(rs));
                }
            }
            return movimentacoes;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar movimentações fiat filtradas", e);
        }
    }

    public long contarPorUsuario(Long usuarioId) {
        String sql = "SELECT COUNT(*) FROM movimentacao_fiat WHERE usuario_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao contar movimentações fiat por usuário", e);
        }
    }

    private MovimentacaoFiat mapear(ResultSet rs) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(rs.getLong("usuario_id"));

        Timestamp ts = rs.getTimestamp("data_hora");
        return new MovimentacaoFiat(
                rs.getLong("id"),
                usuario,
                rs.getBigDecimal("valor"),
                NaturezaMovimentacao.valueOf(rs.getString("natureza")),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
