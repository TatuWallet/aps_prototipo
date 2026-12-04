package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.Usuario;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Serviço de casos de uso relacionados a movimentações fiat (UC-21 a UC-24).
 */
public class MovimentacaoFiatService {

    private final MovimentacaoFiatDAO movimentacaoFiatDAO;
    private final UsuarioDAO usuarioDAO;

    public MovimentacaoFiatService(MovimentacaoFiatDAO movimentacaoFiatDAO, UsuarioDAO usuarioDAO) {
        this.movimentacaoFiatDAO = Objects.requireNonNull(movimentacaoFiatDAO, "movimentacaoFiatDAO é obrigatório.");
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO é obrigatório.");
    }

    public MovimentacaoFiat inserir(Long usuarioId, BigDecimal valor, NaturezaMovimentacao natureza) {
        return inserir(usuarioId, valor, natureza, null);
    }

    public MovimentacaoFiat inserir(Long usuarioId, BigDecimal valor, NaturezaMovimentacao natureza,
                                    LocalDateTime dataHora) {
        Usuario usuario = buscarUsuario(usuarioId);
        validarValor(valor);
        validarNatureza(natureza);
        return movimentacaoFiatDAO.inserir(new MovimentacaoFiat(null, usuario, valor, natureza, dataHora));
    }

    public List<MovimentacaoFiat> listar(Long usuarioId, NaturezaMovimentacao natureza, LocalDateTime de, LocalDateTime ate) {
        return movimentacaoFiatDAO.listarFiltrado(usuarioId, natureza, de, ate);
    }

    public MovimentacaoFiat alterar(Long id, BigDecimal novoValor, NaturezaMovimentacao novaNatureza) {
        MovimentacaoFiat existente = buscarPorId(id);
        validarValor(novoValor);
        validarNatureza(novaNatureza);
        existente.setValor(novoValor);
        existente.setNatureza(novaNatureza);
        movimentacaoFiatDAO.atualizar(existente);
        return existente;
    }

    public void remover(Long id) {
        buscarPorId(id);
        movimentacaoFiatDAO.remover(id);
    }

    private MovimentacaoFiat buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id da movimentação é obrigatório.");
        }
        return movimentacaoFiatDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Movimentação fiat não encontrada para o id: " + id));
    }

    private Usuario buscarUsuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        return usuarioDAO.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + usuarioId));
    }

    private void validarValor(BigDecimal valor) {
        if (valor == null) {
            throw new ValidacaoException("O valor da movimentação é obrigatório.");
        }
        if (valor.signum() <= 0) {
            throw new ValidacaoException("O valor da movimentação deve ser maior que zero: " + valor);
        }
    }

    private void validarNatureza(NaturezaMovimentacao natureza) {
        if (natureza == null) {
            throw new ValidacaoException("A natureza da movimentação é obrigatória.");
        }
    }
}
