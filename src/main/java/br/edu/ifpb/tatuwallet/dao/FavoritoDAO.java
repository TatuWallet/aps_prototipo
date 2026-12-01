package br.edu.ifpb.tatuwallet.dao;

import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FavoritoDAO implements Dao<Favorito> {

    @Override
    public Favorito inserir(Favorito obj) {
        String sql = "INSERT INTO favorito (usuario_id, criptomoeda_id) VALUES (?, ?) RETURNING id";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getUsuario().getId());
            ps.setLong(2, obj.getCriptomoeda().getId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    obj.setId(rs.getLong("id"));
                }
            }
            return obj;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao inserir favorito", e);
        }
    }

    @Override
    public List<Favorito> listar() {
        String sql = "SELECT id, usuario_id, criptomoeda_id FROM favorito ORDER BY id";
        List<Favorito> favoritos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                favoritos.add(mapearBasico(rs));
            }
            return favoritos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar favoritos", e);
        }
    }

    @Override
    public Optional<Favorito> buscarPorId(Long id) {
        String sql = "SELECT id, usuario_id, criptomoeda_id FROM favorito WHERE id = ?";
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
            throw JdbcSupport.traduzirExcecao("Erro ao buscar favorito por id", e);
        }
    }

    @Override
    public void atualizar(Favorito obj) {
        String sql = "UPDATE favorito SET criptomoeda_id = ? WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, obj.getCriptomoeda().getId());
            ps.setLong(2, obj.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao atualizar favorito", e);
        }
    }

    @Override
    public void remover(Long id) {
        String sql = "DELETE FROM favorito WHERE id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao remover favorito", e);
        }
    }

    public List<Favorito> listarPorUsuario(Long usuarioId) {
        String sql = """
                SELECT f.id, f.usuario_id,
                       c.id AS c_id, c.simbolo AS c_simbolo, c.nome AS c_nome
                FROM favorito f
                JOIN criptomoeda c ON c.id = f.criptomoeda_id
                WHERE f.usuario_id = ?
                ORDER BY f.id
                """;
        List<Favorito> favoritos = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    favoritos.add(mapearCompleto(rs));
                }
            }
            return favoritos;
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao listar favoritos por usuário", e);
        }
    }

    public boolean existe(Long usuarioId, Long criptomoedaId) {
        String sql = "SELECT 1 FROM favorito WHERE usuario_id = ? AND criptomoeda_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            ps.setLong(2, criptomoedaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao verificar existência de favorito", e);
        }
    }

    public long contarPorUsuario(Long usuarioId) {
        String sql = "SELECT COUNT(*) FROM favorito WHERE usuario_id = ?";
        try (Connection conn = ConnectionFactory.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw JdbcSupport.traduzirExcecao("Erro ao contar favoritos por usuário", e);
        }
    }

    private Favorito mapearBasico(ResultSet rs) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(rs.getLong("usuario_id"));

        Criptomoeda cripto = new Criptomoeda();
        cripto.setId(rs.getLong("criptomoeda_id"));

        return new Favorito(rs.getLong("id"), usuario, cripto);
    }

    private Favorito mapearCompleto(ResultSet rs) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(rs.getLong("usuario_id"));

        Criptomoeda cripto = new Criptomoeda(
                rs.getLong("c_id"),
                rs.getString("c_simbolo"),
                rs.getString("c_nome")
        );

        return new Favorito(rs.getLong("id"), usuario, cripto);
    }
}
