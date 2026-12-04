package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.blockchain.AnvilClient;
import br.edu.ifpb.tatuwallet.config.ConnectionFactory;
import br.edu.ifpb.tatuwallet.config.ConfiguracaoAplicacao;
import br.edu.ifpb.tatuwallet.dao.CarteiraDAO;
import br.edu.ifpb.tatuwallet.dao.CriptomoedaDAO;
import br.edu.ifpb.tatuwallet.dao.FavoritoDAO;
import br.edu.ifpb.tatuwallet.dao.MovimentacaoFiatDAO;
import br.edu.ifpb.tatuwallet.dao.PrecoHistoricoDAO;
import br.edu.ifpb.tatuwallet.dao.SaldoDAO;
import br.edu.ifpb.tatuwallet.dao.TransacaoDAO;
import br.edu.ifpb.tatuwallet.dao.UsuarioDAO;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.CotacaoService;
import br.edu.ifpb.tatuwallet.service.CriptomoedaService;
import br.edu.ifpb.tatuwallet.service.FavoritoService;
import br.edu.ifpb.tatuwallet.service.MovimentacaoFiatService;
import br.edu.ifpb.tatuwallet.service.SaldoService;
import br.edu.ifpb.tatuwallet.service.TransacaoService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;

import java.io.InputStream;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Ponto de entrada e raiz de composição da aplicação de console Tatu Wallet.
 *
 * <p>Cria manualmente ConnectionFactory, DAOs, AnvilClient e services, testa a conexão com o banco,
 * verifica a disponibilidade do Anvil e apresenta o menu principal.</p>
 */
public class MenuPrincipal {

    private final Console console;
    private final InputStream entrada;
    private final PrintStream saida;

    public MenuPrincipal(InputStream entrada, PrintStream saida) {
        this.entrada = entrada;
        this.saida = saida;
        this.console = new Console(entrada, saida);
    }

    public void executar() {
        ConfiguracaoAplicacao configuracao;
        try {
            configuracao = ConfiguracaoAplicacao.carregar();
        } catch (IllegalArgumentException erro) {
            console.getOut().println("Configuração inválida da aplicação: " + erro.getMessage());
            return;
        }
        console.getOut().println("=== Tatu Wallet ===");
        console.getOut().println();

        if (!testarConexaoBanco()) {
            return;
        }

        AnvilClient anvilClient = new AnvilClient(configuracao.getAnvilUrl());
        verificarAnvil(anvilClient);

        UsuarioDAO usuarioDAO = new UsuarioDAO();
        CarteiraDAO carteiraDAO = new CarteiraDAO();
        SaldoDAO saldoDAO = new SaldoDAO();
        TransacaoDAO transacaoDAO = new TransacaoDAO();
        CriptomoedaDAO criptomoedaDAO = new CriptomoedaDAO();
        PrecoHistoricoDAO precoHistoricoDAO = new PrecoHistoricoDAO();
        MovimentacaoFiatDAO movimentacaoFiatDAO = new MovimentacaoFiatDAO();
        FavoritoDAO favoritoDAO = new FavoritoDAO();

        UsuarioService usuarioService = new UsuarioService(usuarioDAO, carteiraDAO, favoritoDAO, movimentacaoFiatDAO);
        CarteiraService carteiraService = new CarteiraService(carteiraDAO, usuarioDAO, saldoDAO, transacaoDAO, anvilClient);
        SaldoService saldoService = new SaldoService(saldoDAO, carteiraDAO, anvilClient);
        TransacaoService transacaoService = new TransacaoService(carteiraDAO, transacaoDAO, anvilClient);
        CriptomoedaService criptomoedaService = new CriptomoedaService(criptomoedaDAO);
        CotacaoService cotacaoService = new CotacaoService(precoHistoricoDAO, criptomoedaDAO);
        MovimentacaoFiatService movimentacaoService = new MovimentacaoFiatService(movimentacaoFiatDAO, usuarioDAO);
        FavoritoService favoritoService = new FavoritoService(favoritoDAO, usuarioDAO, criptomoedaDAO, cotacaoService);

        MenuUsuarios menuUsuarios = new MenuUsuarios(usuarioService, console);
        MenuCarteiras menuCarteiras = new MenuCarteiras(carteiraService, usuarioService, console);
        MenuSaldos menuSaldos = new MenuSaldos(saldoService, carteiraService, console);
        MenuTransacoes menuTransacoes = new MenuTransacoes(transacaoService, carteiraService, console);
        MenuCotacoes menuCotacoes = new MenuCotacoes(cotacaoService, criptomoedaService, console);
        MenuMovimentacoesFiat menuMovimentacoes = new MenuMovimentacoesFiat(movimentacaoService, usuarioService, console);
        MenuFavoritos menuFavoritos = new MenuFavoritos(favoritoService, usuarioService, criptomoedaService, console);

        int opcao;
        do {
            console.getOut().println();
            console.getOut().println("MENU PRINCIPAL");
            console.getOut().println("  1) Usuários");
            console.getOut().println("  2) Carteiras");
            console.getOut().println("  3) Saldos");
            console.getOut().println("  4) Transações");
            console.getOut().println("  5) Cotações");
            console.getOut().println("  6) Movimentações Fiat");
            console.getOut().println("  7) Favoritos");
            console.getOut().println("  0) Sair");

            opcao = console.lerInteiro("Opção:");
            switch (opcao) {
                case 1 -> menuUsuarios.executar();
                case 2 -> menuCarteiras.executar();
                case 3 -> menuSaldos.executar();
                case 4 -> menuTransacoes.executar();
                case 5 -> menuCotacoes.executar();
                case 6 -> menuMovimentacoes.executar();
                case 7 -> menuFavoritos.executar();
                case 0 -> console.getOut().println("Encerrando Tatu Wallet. Até logo!");
                default -> console.getOut().println("Opção inválida. Escolha entre 0 e 7.");
            }
        } while (opcao != 0);
    }

    private boolean testarConexaoBanco() {
        try (Connection conexao = ConnectionFactory.getConnection()) {
            console.getOut().println("Conexão com o banco de dados estabelecida.");
            return true;
        } catch (PersistenciaException e) {
            console.getOut().println("Não foi possível conectar ao banco de dados PostgreSQL.");
            console.getOut().println("Causa provável: o container docker 'tatu-pg' pode não estar rodando na porta 5433,");
            console.getOut().println("ou os bancos tatuwallet_aps / tatuwallet_test podem não ter sido criados,");
            console.getOut().println("ou os scripts 01_schema.sql e 02_seed.sql podem não ter sido aplicados.");
            console.getOut().println("Detalhe técnico: " + e.getMessage());
            return false;
        } catch (SQLException e) {
            console.getOut().println("Não foi possível conectar ao banco de dados PostgreSQL.");
            console.getOut().println("Detalhe técnico: " + e.getMessage());
            return false;
        }

    }

    private void verificarAnvil(AnvilClient anvilClient) {
        if (anvilClient.estaDisponivel()) {
            console.getOut().println("Anvil disponível em " + anvilClient.getRpcUrl() + ".");
        } else {
            console.getOut().println("AVISO: o nó Anvil não está disponível em " + anvilClient.getRpcUrl() + ".");
            console.getOut().println("Operações de blockchain (saldos on-chain e envio de transações) ficarão indisponíveis.");
        }
    }

    public static void main(String[] args) {
        if (ConfiguracaoAplicacao.exigeInicializadorPortatil()) {
            System.err.println("Para preparar os serviços locais, abra TatuWalletConsole.exe na raiz da distribuição.");
            System.exit(10);
        }
        new MenuPrincipal(System.in, System.out).executar();
    }
}

