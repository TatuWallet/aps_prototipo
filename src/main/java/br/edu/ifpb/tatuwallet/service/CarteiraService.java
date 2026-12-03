package br.edu.ifpb.tatuwallet.service;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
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

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Serviço de casos de uso relacionados a carteiras (UC-05 a UC-08).
 */
public class CarteiraService {

    private static final int TAMANHO_MAXIMO_APELIDO = 100;

    private final CarteiraDAO carteiraDAO;
    private final UsuarioDAO usuarioDAO;
    private final SaldoDAO saldoDAO;
    private final TransacaoDAO transacaoDAO;
    private final AnvilClient anvilClient;

    public CarteiraService(CarteiraDAO carteiraDAO,
                           UsuarioDAO usuarioDAO,
                           SaldoDAO saldoDAO,
                           TransacaoDAO transacaoDAO,
                           AnvilClient anvilClient) {
        this.carteiraDAO = Objects.requireNonNull(carteiraDAO, "carteiraDAO é obrigatório.");
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO é obrigatório.");
        this.saldoDAO = Objects.requireNonNull(saldoDAO, "saldoDAO é obrigatório.");
        this.transacaoDAO = Objects.requireNonNull(transacaoDAO, "transacaoDAO é obrigatório.");
        this.anvilClient = Objects.requireNonNull(anvilClient, "anvilClient é obrigatório.");
    }

    public Carteira criarCarteiraAnvil(Long usuarioId, String apelido) {
        Usuario usuario = validarUsuarioExistente(usuarioId);
        String apelidoLimpo = normalizarApelido(apelido);

        List<String> contasAnvil = anvilClient.listarContas();
        if (contasAnvil == null || contasAnvil.isEmpty()) {
            throw new ValidacaoException(
                    "Nenhuma conta disponível foi retornada pelo nó Anvil. "
                            + "Inicie o Anvil com contas ativas (ex.: anvil --accounts 10)."
            );
        }

        Set<String> enderecosCadastrados = carregarEnderecosCadastrados();
        RegistroDuplicadoException ultimoConflito = null;

        for (String conta : contasAnvil) {
            String enderecoNormalizado = normalizarEndereco(conta);
            if (enderecosCadastrados.contains(enderecoNormalizado)) {
                continue;
            }
            try {
                return carteiraDAO.inserir(
                        new Carteira(null, enderecoNormalizado, TipoCarteira.CRIADA, apelidoLimpo, usuario)
                );
            } catch (RegistroDuplicadoException e) {
                if (!isConflitoEndereco(e, enderecoNormalizado)) {
                    throw e;
                }
                ultimoConflito = e;
                enderecosCadastrados.add(enderecoNormalizado);
            }
        }

        if (ultimoConflito != null) {
            throw new RegistroDuplicadoException(
                    "Conflito concorrente ao atribuir conta do Anvil: todas as contas disponíveis foram "
                            + "ocupadas simultaneamente. Tente novamente.",
                    ultimoConflito
            );
        }

        throw new ValidacaoException(
                "Todas as " + contasAnvil.size() + " contas da pool do Anvil já estão cadastradas. "
                        + "Para cadastrar novas carteiras, reinicie o Anvil com uma pool maior "
                        + "(ex.: anvil --accounts 20)."
        );
    }

    public Carteira importarCarteira(Long usuarioId, String endereco, String apelido) {
        return inserirManual(usuarioId, endereco, TipoCarteira.IMPORTADA, apelido);
    }

    public Carteira inserir(Long usuarioId, String endereco, TipoCarteira tipo, String apelido) {
        if (tipo == null) {
            throw new ValidacaoException("O tipo da carteira é obrigatório.");
        }
        return inserirManual(usuarioId, endereco, tipo, apelido);
    }

    private Carteira inserirManual(Long usuarioId, String endereco, TipoCarteira tipo, String apelido) {
        Usuario usuario = validarUsuarioExistente(usuarioId);
        String enderecoNormalizado = normalizarEndereco(endereco);
        String apelidoLimpo = normalizarApelido(apelido);

        if (carteiraDAO.buscarPorEnderecoGlobal(enderecoNormalizado).isPresent()) {
            throw new RegistroDuplicadoException("Endereço já cadastrado: " + enderecoNormalizado);
        }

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

    private Usuario validarUsuarioExistente(Long usuarioId) {
        if (usuarioId == null) {
            throw new ValidacaoException("O id do usuário é obrigatório.");
        }
        return usuarioDAO.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegistroNaoEncontradoException("Usuário não encontrado para o id: " + usuarioId));
    }

    private String normalizarEndereco(String endereco) {
        try {
            return ValidadorEndereco.normalizar(endereco);
        } catch (IllegalArgumentException e) {
            throw new ValidacaoException(e.getMessage(), e);
        }
    }

    private Set<String> carregarEnderecosCadastrados() {
        List<Carteira> existentes = carteiraDAO.listar();
        Set<String> enderecos = new HashSet<>(existentes.size());
        for (Carteira c : existentes) {
            if (c.getEndereco() != null) {
                enderecos.add(c.getEndereco().toLowerCase(Locale.ROOT));
            }
        }
        return enderecos;
    }

    private boolean isConflitoEndereco(RegistroDuplicadoException ex, String enderecoNormalizado) {
        Throwable atual = ex;
        while (atual != null) {
            String msg = atual.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase(Locale.ROOT);
                if (lower.contains("uk_carteira_endereco_lower")
                        || lower.contains("uk_carteira_usuario_endereco")) {
                    return true;
                }
            }
            atual = atual.getCause();
        }
        return carteiraDAO.buscarPorEnderecoGlobal(enderecoNormalizado).isPresent();
    }

    private String normalizarApelido(String apelido) {
        if (apelido == null || apelido.isBlank()) {
            return null;
        }
        String limpo = apelido.trim();
        if (limpo.length() > TAMANHO_MAXIMO_APELIDO) {
            throw new ValidacaoException("O apelido da carteira deve ter no máximo " + TAMANHO_MAXIMO_APELIDO + " caracteres.");
        }
        return limpo;
    }
}
