package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Serviço de casos de uso relacionados a usuários (UC-01 a UC-04).
 */
public class UsuarioService {

    private static final Pattern PADRAO_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UsuarioDAO usuarioDAO;
    private final CarteiraDAO carteiraDAO;
    private final FavoritoDAO favoritoDAO;
    private final MovimentacaoFiatDAO movimentacaoFiatDAO;

    public UsuarioService(UsuarioDAO usuarioDAO,
                          CarteiraDAO carteiraDAO,
                          FavoritoDAO favoritoDAO,
                          MovimentacaoFiatDAO movimentacaoFiatDAO) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO é obrigatório.");
        this.carteiraDAO = Objects.requireNonNull(carteiraDAO, "carteiraDAO é obrigatório.");
        this.favoritoDAO = Objects.requireNonNull(favoritoDAO, "favoritoDAO é obrigatório.");
        this.movimentacaoFiatDAO = Objects.requireNonNull(movimentacaoFiatDAO, "movimentacaoFiatDAO é obrigatório.");
    }

    public Usuario inserir(String nome, String email) {
        String nomeLimpo = validarNome(nome);
        String emailNormalizado = validarEmail(email);

        if (usuarioDAO.existePorEmail(emailNormalizado)) {
            throw new RegistroDuplicadoException("Já existe um usuário cadastrado com o e-mail: " + emailNormalizado);
        }

        return usuarioDAO.inserir(new Usuario(null, nomeLimpo, emailNormalizado));
    }

    public List<Usuario> listar() {
        return usuarioDAO.listar();
    }

    public Usuario buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        return usuarioDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + id));
    }

    public Usuario alterar(Long id, String nome, String email) {
        Usuario existente = buscarPorId(id);
        String nomeLimpo = validarNome(nome);
        String emailNormalizado = validarEmail(email);

        if (usuarioDAO.existeOutroComEmail(emailNormalizado, id)) {
            throw new RegistroDuplicadoException("Já existe outro usuário cadastrado com o e-mail: " + emailNormalizado);
        }

        existente.setNome(nomeLimpo);
        existente.setEmail(emailNormalizado);
        usuarioDAO.atualizar(existente);
        return existente;
    }

    public void remover(Long id) {
        buscarPorId(id);
        usuarioDAO.remover(id);
    }

    public VinculosUsuario vinculos(Long id) {
        buscarPorId(id);
        long carteiras = carteiraDAO.contarPorUsuario(id);
        long favoritos = favoritoDAO.contarPorUsuario(id);
        long movimentacoes = movimentacaoFiatDAO.contarPorUsuario(id);
        return new VinculosUsuario(carteiras, favoritos, movimentacoes);
    }

    private String validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new ValidacaoException("O nome do usuário é obrigatório.");
        }
        return nome.trim();
    }

    private String validarEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidacaoException("O e-mail do usuário é obrigatório.");
        }
        String limpo = email.trim().toLowerCase(Locale.ROOT);
        if (!PADRAO_EMAIL.matcher(limpo).matches()) {
            throw new ValidacaoException("Formato de e-mail inválido: " + email);
        }
        return limpo;
    }
}
