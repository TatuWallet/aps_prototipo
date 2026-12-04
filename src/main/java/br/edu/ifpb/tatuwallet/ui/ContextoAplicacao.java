package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.config.ConfiguracaoAplicacao;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.PrecoHistoricoDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.CotacaoService;
import br.edu.ifpb.tatuwallet.service.CriptomoedaService;
import br.edu.ifpb.tatuwallet.service.FavoritoService;
import br.edu.ifpb.tatuwallet.service.MovimentacaoFiatService;
import br.edu.ifpb.tatuwallet.service.SaldoService;
import br.edu.ifpb.tatuwallet.service.TransacaoService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;

/**
 * Raiz de composição da interface gráfica.
 *
 * <p>Replica a montagem manual de dependências já usada por {@link MenuPrincipal}:
 * cria os DAOs, o {@link AnvilClient} e os services existentes, sem alterar o backend.
 * Nenhuma conexão é aberta na construção; os DAOs abrem conexão apenas quando um caso
 * de uso é executado.</p>
 */
public final class ContextoAplicacao {

    private Usuario usuarioAtivo;

    private final AnvilClient anvilClient;
    private final UsuarioService usuarioService;
    private final CarteiraService carteiraService;
    private final SaldoService saldoService;
    private final TransacaoService transacaoService;
    private final CriptomoedaService criptomoedaService;
    private final CotacaoService cotacaoService;
    private final MovimentacaoFiatService movimentacaoFiatService;
    private final FavoritoService favoritoService;

    public ContextoAplicacao() {
        this(ConfiguracaoAplicacao.carregar());
    }

    public ContextoAplicacao(ConfiguracaoAplicacao configuracao) {
        UsuarioDAO usuarioDAO = new UsuarioDAO();
        CarteiraDAO carteiraDAO = new CarteiraDAO();
        SaldoDAO saldoDAO = new SaldoDAO();
        TransacaoDAO transacaoDAO = new TransacaoDAO();
        CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
        PrecoHistoricoDAO precoHistoricoDAO = new PrecoHistoricoDAO();
        MovimentacaoFiatDAO movimentacaoFiatDAO = new MovimentacaoFiatDAO();
        FavoritoDAO favoritoDAO = new FavoritoDAO();

        this.anvilClient = new AnvilClient(configuracao.getAnvilUrl());
        this.usuarioService = new UsuarioService(usuarioDAO, carteiraDAO, favoritoDAO, movimentacaoFiatDAO);
        this.carteiraService = new CarteiraService(carteiraDAO, usuarioDAO, saldoDAO, transacaoDAO, anvilClient);
        this.saldoService = new SaldoService(saldoDAO, carteiraDAO, anvilClient);
        this.transacaoService = new TransacaoService(carteiraDAO, transacaoDAO, anvilClient);
        this.criptomoedaService = new CriptomoedaService(criptomoedaDAO);
        this.cotacaoService = new CotacaoService(precoHistoricoDAO, criptomoedaDAO);
        this.movimentacaoFiatService = new MovimentacaoFiatService(movimentacaoFiatDAO, usuarioDAO);
        this.favoritoService = new FavoritoService(favoritoDAO, usuarioDAO, criptomoedaDAO, cotacaoService);
    }

    public AnvilClient getAnvilClient() {
        return anvilClient;
    }

    public UsuarioService getUsuarioService() {
        return usuarioService;
    }

    public CarteiraService getCarteiraService() {
        return carteiraService;
    }

    public SaldoService getSaldoService() {
        return saldoService;
    }

    public TransacaoService getTransacaoService() {
        return transacaoService;
    }

    public CriptomoedaService getCriptomoedaService() {
        return criptomoedaService;
    }

    public CotacaoService getCotacaoService() {
        return cotacaoService;
    }

    public MovimentacaoFiatService getMovimentacaoFiatService() {
        return movimentacaoFiatService;
    }

    public FavoritoService getFavoritoService() {
        return favoritoService;
    }

    public Usuario getUsuarioAtivo() { return usuarioAtivo; }

    public synchronized void entrar(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) throw new IllegalArgumentException("Selecione uma conta válida.");
        usuarioAtivo = usuario;
    }

    public synchronized void trocarConta(Usuario usuario) { entrar(usuario); }

    /** Atualiza os dados do perfil ativo sem trocar sua identidade nem reconstruir os services. */
    public synchronized boolean atualizarUsuarioAtivo(Usuario atualizado) {
        if (usuarioAtivo == null || atualizado == null || atualizado.getId() == null
                || !usuarioAtivo.getId().equals(atualizado.getId())) {
            return false;
        }
        usuarioAtivo = atualizado;
        return true;
    }

    public synchronized void sair() { usuarioAtivo = null; }
}
