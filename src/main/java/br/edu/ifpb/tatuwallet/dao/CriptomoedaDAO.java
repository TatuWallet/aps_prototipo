package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CriptomoedaDAO implements Dao<Criptomoeda> {

    @Override
    public Criptomoeda inserir(Criptomoeda obj) {
        String sql = "INSERT INTO criptomoeda (simbolo, nome) VALUES (?, ?) RETURNING id";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, obj.getSimbolo());
            ps.setString(2, obj.getNome());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir criptomoeda", e);
        }
    }

    @Override
    public List<Criptomoeda> listar() {
        String sql = "SELECT id, simbolo, nome FROM criptomoeda ORDER BY id";
        List<Criptomoeda> criptos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                criptos.add(mapear(rs));
            }
            return criptos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar criptomoedas", e);
        }
    }

    @Override
    public Optional<Criptomoeda> buscarPorId(Long id) {
        String sql = "SELECT id, simbolo, nome FROM criptomoeda WHERE id = ?";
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
            throw JdbcSupport.traduzirExcecao("Erro ao buscar criptomoeda por id", e);
        }
    }

    @Override
    public void atualizar(Criptomoeda obj) {
        String sql = "UPDATE criptomoeda SET simbolo = ?, nome = ? WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, obj.getSimbolo());
            ps.setString(2, obj.getNome());
            ps.setLong(3, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar criptomoeda", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM criptomoeda WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover criptomoeda", e);
        }
    }

    public Optional<Criptomoeda> buscarPorSimbolo(String simbolo) {
        String sql = "SELECT id, simbolo, nome FROM criptomoeda WHERE UPPER(simbolo) = UPPER(?)";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, simbolo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar criptomoeda por símbolo", e);
        }
    }

    private Criptomoeda mapear(ResultSet rs) throws SQLException {
        return new Criptomoeda(
                rs.getLong("id"),
                rs.getString("simbolo"),
                rs.getString("nome")
        );
    }
}
