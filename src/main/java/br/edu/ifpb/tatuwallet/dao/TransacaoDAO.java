package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.Transacao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TransacaoDAO implements Dao<Transacao> {

    @Override
    public Transacao inserir(Transacao obj) {
        String sql = """
                INSERT INTO transacao (carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora)
                VALUES (?, ?, ?, ?, COALESCE(?, 'PENDENTE'), COALESCE(?, now()))
                RETURNING id, status, data_hora
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCarteiraOrigem().getId());
            ps.setString(2, obj.getEnderecoDestino());
            ps.setBigDecimal(3, obj.getValorEth());
            JdbcSupport.setStringOrNull(ps, 4, obj.getHash());
            JdbcSupport.setStringOrNull(ps, 5, obj.getStatus() != null ? obj.getStatus().name() : null);
            JdbcSupport.setTimestampOrNull(ps, 6, obj.getDataHora());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                    obj.setStatus(StatusTransacao.valueOf(rs.getString("status")));
                    obj.setDataHora(rs.getTimestamp("data_hora").toLocalDateTime());
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir transação", e);
        }
    }

    @Override
    public List<Transacao> listar() {
        String sql = "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora FROM transacao ORDER BY data_hora ASC, id ASC";
        List<Transacao> transacoes = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                transacoes.add(mapear(rs));
            }
            return transacoes;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar transações", e);
        }
    }

    @Override
    public Optional<Transacao> buscarPorId(Long id) {
        String sql = "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora FROM transacao WHERE id = ?";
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
            throw JdbcSupport.traduzirExcecao("Erro ao buscar transação por id", e);
        }
    }

    @Override
    public void atualizar(Transacao obj) {
        String sql = """
                UPDATE transacao
                SET carteira_origem_id = ?, endereco_destino = ?, valor_eth = ?, hash = ?,
                    status = COALESCE(?, 'PENDENTE'), data_hora = COALESCE(?, now())
                WHERE id = ?
                """;
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCarteiraOrigem().getId());
            ps.setString(2, obj.getEnderecoDestino());
            ps.setBigDecimal(3, obj.getValorEth());
            JdbcSupport.setStringOrNull(ps, 4, obj.getHash());
            JdbcSupport.setStringOrNull(ps, 5, obj.getStatus() != null ? obj.getStatus().name() : null);
            JdbcSupport.setTimestampOrNull(ps, 6, obj.getDataHora());
            ps.setLong(7, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar transação", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM transacao WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover transação", e);
        }
    }

    public List<Transacao> listarPorCarteira(Carteira carteira) {
        boolean temEndereco = carteira.getEndereco() != null && !carteira.getEndereco().isBlank();
        String sql = temEndereco
                ? "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora " +
                  "FROM transacao WHERE carteira_origem_id = ? OR LOWER(endereco_destino) = LOWER(?) " +
                  "ORDER BY data_hora ASC, id ASC"
                : "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora " +
                  "FROM transacao WHERE carteira_origem_id = ? ORDER BY data_hora ASC, id ASC";

        List<Transacao> transacoes = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, carteira.getId());
            if (temEndereco) {
                ps.setString(2, carteira.getEndereco());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    transacoes.add(mapear(rs));
                }
            }
            return transacoes;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar transações por carteira", e);
        }
    }

    public void atualizarStatus(Long id, StatusTransacao novo) {
        String sql = "UPDATE transacao SET status = ? WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, novo.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar status da transação", e);
        }
    }

    public List<Transacao> listarPendentes() {
        String sql = "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora FROM transacao WHERE status = 'PENDENTE' ORDER BY data_hora ASC, id ASC";
        List<Transacao> transacoes = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                transacoes.add(mapear(rs));
            }
            return transacoes;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar transações pendentes", e);
        }
    }

    public Optional<Transacao> buscarPorHash(String hash) {
        String sql = "SELECT id, carteira_origem_id, endereco_destino, valor_eth, hash, status, data_hora FROM transacao WHERE hash = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, hash);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar transação por hash", e);
        }
    }

    public long contarPorCarteira(Long carteiraId) {
        String sql = "SELECT COUNT(*) FROM transacao WHERE carteira_origem_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, carteiraId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao contar transações por carteira", e);
        }
    }

    private Transacao mapear(ResultSet rs) throws SQLException {
        Carteira origem = new Carteira();
        origem.setId(rs.getLong("carteira_origem_id"));

        Timestamp ts = rs.getTimestamp("data_hora");
        return new Transacao(
                rs.getLong("id"),
                origem,
                rs.getString("endereco_destino"),
                rs.getBigDecimal("valor_eth"),
                rs.getString("hash"),
                StatusTransacao.valueOf(rs.getString("status")),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
