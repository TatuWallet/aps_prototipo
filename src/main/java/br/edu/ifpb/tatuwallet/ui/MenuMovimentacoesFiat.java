package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.MovimentacaoFiatService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Menu de casos de uso de movimentações fiat (UC-21 a UC-24).
 */
public class MenuMovimentacoesFiat {

    private final MovimentacaoFiatService movimentacaoService;
    private final UsuarioService usuarioService;
    private final Console console;

    public MenuMovimentacoesFiat(MovimentacaoFiatService movimentacaoService, UsuarioService usuarioService, Console console) {
        this.movimentacaoService = movimentacaoService;
        this.usuarioService = usuarioService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "MOVIMENTAÇÕES FIAT", List.of(
                    "Inserir movimentação (UC-21)",
                    "Listar movimentações (UC-22)",
                    "Alterar movimentação (UC-23)",
                    "Remover movimentação (UC-24)"
            ));
            switch (opcao) {
                case 1 -> UiUtils.executar(console, this::inserir);
                case 2 -> UiUtils.executar(console, this::listar);
                case 3 -> UiUtils.executar(console, this::alterar);
                case 4 -> UiUtils.executar(console, this::remover);
                default -> { }
            }
        } while (opcao != 0);
    }

    private void inserir() {
        Usuario usuario = selecionarUsuario("Selecione o usuário");
        if (usuario == null) return;
        BigDecimal valor = console.lerDecimal("Valor (> 0):");
        NaturezaMovimentacao natureza = selecionarNatureza();
        MovimentacaoFiat criada = movimentacaoService.inserir(usuario.getId(), valor, natureza);
        console.getOut().println("Movimentação registrada com ID " + criada.getId() + ".");
    }

    private void listar() {
        Long usuarioId = null;
        if (console.confirmar("Filtrar por usuário")) {
            Usuario usuario = selecionarUsuario("Selecione o usuário");
            if (usuario == null) return;
            usuarioId = usuario.getId();
        }
        NaturezaMovimentacao natureza = null;
        if (console.confirmar("Filtrar por natureza")) {
            natureza = selecionarNatureza();
        }
        LocalDateTime de = console.lerDataHoraOpcional("Data inicial (dd/MM/yyyy HH:mm, Enter para ignorar):");
        LocalDateTime ate = console.lerDataHoraOpcional("Data final (dd/MM/yyyy HH:mm, Enter para ignorar):");
        List<MovimentacaoFiat> movs = movimentacaoService.listar(usuarioId, natureza, de, ate);
        if (movs.isEmpty()) {
            console.getOut().println("Nenhuma movimentação encontrada.");
            return;
        }
        List<List<String>> linhas = movs.stream()
                .map(m -> List.of(
                        String.valueOf(m.getId()),
                        m.getUsuario() != null ? String.valueOf(m.getUsuario().getId()) : "-",
                        UiUtils.formatarEth(m.getValor()),
                        m.getNatureza() != null ? m.getNatureza().name() : "-",
                        UiUtils.formatarDataHora(m.getDataHora())))
                .toList();
        console.imprimirTabela(List.of("ID", "Usuário", "Valor", "Natureza", "Data/Hora"), linhas);
    }

    private void alterar() {
        MovimentacaoFiat mov = selecionarMovimentacao("Selecione a movimentação a alterar");
        if (mov == null) return;
        BigDecimal novoValor = console.lerDecimal("Novo valor (> 0):");
        NaturezaMovimentacao novaNatureza = selecionarNatureza();
        MovimentacaoFiat alterada = movimentacaoService.alterar(mov.getId(), novoValor, novaNatureza);
        console.getOut().println("Movimentação " + alterada.getId() + " alterada com sucesso.");
    }

    private void remover() {
        MovimentacaoFiat mov = selecionarMovimentacao("Selecione a movimentação a remover");
        if (mov == null) return;
        console.getOut().println("Movimentação: ID " + mov.getId() + ", valor " + UiUtils.formatarEth(mov.getValor())
                + ", natureza " + mov.getNatureza().name() + ", " + UiUtils.formatarDataHora(mov.getDataHora()));
        if (console.confirmar("Confirma a exclusão da movimentação")) {
            movimentacaoService.remover(mov.getId());
            console.getOut().println("Movimentação removida com sucesso.");
        } else {
            console.getOut().println("Exclusão cancelada.");
        }
    }

    private Usuario selecionarUsuario(String titulo) {
        List<Usuario> usuarios = usuarioService.listar();
        if (usuarios.isEmpty()) {
            console.getOut().println("Não há usuários cadastrados.");
            return null;
        }
        List<String> opcoes = usuarios.stream()
                .map(u -> u.getId() + " - " + u.getNome() + " (" + u.getEmail() + ")")
                .toList();
        return usuarios.get(console.escolherOpcao(titulo, opcoes) - 1);
    }

    private MovimentacaoFiat selecionarMovimentacao(String titulo) {
        List<MovimentacaoFiat> movs = movimentacaoService.listar(null, null, null, null);
        if (movs.isEmpty()) {
            console.getOut().println("Não há movimentações cadastradas.");
            return null;
        }
        List<String> opcoes = movs.stream()
                .map(m -> m.getId() + " - usuário " + (m.getUsuario() != null ? m.getUsuario().getId() : "-")
                        + " " + UiUtils.formatarEth(m.getValor()) + " " + m.getNatureza().name())
                .toList();
        return movs.get(console.escolherOpcao(titulo, opcoes) - 1);
    }

    private NaturezaMovimentacao selecionarNatureza() {
        int indice = console.escolherOpcao("Natureza", List.of("APORTE", "RETIRADA"));
        return NaturezaMovimentacao.values()[indice - 1];
    }
}
