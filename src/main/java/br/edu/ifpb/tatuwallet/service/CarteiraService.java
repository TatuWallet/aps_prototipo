package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;

import java.util.List;
import java.util.Objects;

/**
 * Serviço de casos de uso relacionados a carteiras (UC-05 a UC-08).
 */
public class CarteiraService {

    private final CarteiraDAO carteiraDAO;
    private final UsuarioDAO usuarioDAO;
    private final SaldoDAO saldoDAO;
    private final TransacaoDAO transacaoDAO;

    public CarteiraService(CarteiraDAO carteiraDAO,
                           UsuarioDAO usuarioDAO,
                           SaldoDAO saldoDAO,
                           TransacaoDAO transacaoDAO) {
        this.carteiraDAO = Objects.requireNonNull(carteiraDAO, "carteiraDAO é obrigatório.");
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO é obrigatório.");
        this.saldoDAO = Objects.requireNonNull(saldoDAO, "saldoDAO é obrigatório.");
        this.transacaoDAO = Objects.requireNonNull(transacaoDAO, "transacaoDAO é obrigatório.");
    }

    public Carteira inserir(Long usuarioId, String endereco, TipoCarteira tipo, String apelido) {
        if (usuarioId == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        if (tipo == null) {
            throw new ValidacaoException("O tipo da carteira é obrigatório.");
        }

        String enderecoNormalizado;
        try {
            enderecoNormalizado = ValidadorEndereco.normalizar(endereco);
        } catch (IllegalArgumentException e) {
            throw new ValidacaoException(e.getMessage(), e);
        }

        Usuario usuario = usuarioDAO.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + usuarioId));

        if (carteiraDAO.buscarPorEndereco(usuarioId, enderecoNormalizado).isPresent()) {
            throw new RegistroDuplicadoException("Endereço já cadastrado para este usuário: " + enderecoNormalizado);
        }

        String apelidoLimpo = normalizarApelido(apelido);
        return carteiraDAO.inserir(new Carteira(null, enderecoNormalizado, tipo, apelidoLimpo, usuario));
    }

    public List<Carteira> listar() {
        return carteiraDAO.listar();
    }

    public List<Carteira> listarPorUsuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        usuarioDAO.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + usuarioId));
        return carteiraDAO.listarPorUsuario(usuarioId);
    }

    public Carteira buscarPorId(Long id) {
        if (id == null) {
            throw new ValidacaoException("O id da carteira é obrigatório.");
        }
        return carteiraDAO.buscarPorId(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Carteira não encontrada para o id: " + id));
    }

    public Carteira alterar(Long id, TipoCarteira tipo, String apelido) {
        Carteira existente = buscarPorId(id);
        if (tipo == null) {
            throw new ValidacaoException("O tipo da carteira é obrigatório.");
        }
        existente.setTipo(tipo);
        existente.setApelido(normalizarApelido(apelido));
        carteiraDAO.atualizar(existente);
        return existente;
    }

    public void remover(Long id) {
        buscarPorId(id);
        carteiraDAO.remover(id);
    }

    public VinculosCarteira vinculos(Long id) {
        buscarPorId(id);
        long snapshots = saldoDAO.contarPorCarteira(id);
        long transacoes = transacaoDAO.contarPorCarteira(id);
        return new VinculosCarteira(snapshots, transacoes);
    }

    private String normalizarApelido(String apelido) {
        if (apelido == null || apelido.isBlank()) {
            return null;
        }
        return apelido.trim();
    }
}
