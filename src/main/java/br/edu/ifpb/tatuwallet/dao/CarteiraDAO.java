package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CarteiraDAO implements Dao<Carteira> {

    @Override
    public Carteira inserir(Carteira obj) {
        String sql = "INSERT INTO carteira (usuario_id, endereco, tipo, apelido) VALUES (?, ?, ?, ?) RETURNING id";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getUsuario().getId());
            ps.setString(2, obj.getEndereco());
            ps.setString(3, obj.getTipo().name());
            JdbcSupport.setStringOrNull(ps, 4, obj.getApelido());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir carteira", e);
        }
    }

    @Override
    public List<Carteira> listar() {
        String sql = "SELECT id, usuario_id, endereco, tipo, apelido FROM carteira ORDER BY id";
        List<Carteira> carteiras = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                carteiras.add(mapear(rs));
            }
            return carteiras;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar carteiras", e);
        }
    }

    @Override
    public Optional<Carteira> buscarPorId(Long id) {
        String sql = "SELECT id, usuario_id, endereco, tipo, apelido FROM carteira WHERE id = ?";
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
            throw JdbcSupport.traduzirExcecao("Erro ao buscar carteira por id", e);
        }
    }

    @Override
    public void atualizar(Carteira obj) {
        String sql = "UPDATE carteira SET tipo = ?, apelido = ? WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, obj.getTipo().name());
            JdbcSupport.setStringOrNull(ps, 2, obj.getApelido());
            ps.setLong(3, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar carteira", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM carteira WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover carteira", e);
        }
    }

    public List<Carteira> listarPorUsuario(Long usuarioId) {
        String sql = "SELECT id, usuario_id, endereco, tipo, apelido FROM carteira WHERE usuario_id = ? ORDER BY id";
        List<Carteira> carteiras = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    carteiras.add(mapear(rs));
                }
            }
            return carteiras;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar carteiras por usuário", e);
        }
    }

    public Optional<Carteira> buscarPorEndereco(Long usuarioId, String endereco) {
        String sql = "SELECT id, usuario_id, endereco, tipo, apelido FROM carteira WHERE usuario_id = ? AND LOWER(endereco) = LOWER(?)";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            ps.setString(2, endereco);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar carteira por endereço", e);
        }
    }

    public Optional<Carteira> buscarPorEnderecoGlobal(String endereco) {
        String sql = "SELECT id, usuario_id, endereco, tipo, apelido FROM carteira WHERE LOWER(endereco) = LOWER(?) ORDER BY id LIMIT 1";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, endereco);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao buscar carteira globalmente por endereço", e);
        }
    }

    public long contarPorUsuario(Long usuarioId) {
        String sql = "SELECT COUNT(*) FROM carteira WHERE usuario_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao contar carteiras por usuário", e);
        }
    }

    private Carteira mapear(ResultSet rs) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(rs.getLong("usuario_id"));

        return new Carteira(
                rs.getLong("id"),
                rs.getString("endereco"),
                TipoCarteira.valueOf(rs.getString("tipo")),
                rs.getString("apelido"),
                usuario
        );
    }
}
