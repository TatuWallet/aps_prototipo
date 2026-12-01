package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import br.edu.ifpb.tatuwallet.service.CotacaoService;
import br.edu.ifpb.tatuwallet.service.CriptomoedaService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Menu de casos de uso de cotações (UC-17 a UC-20).
 */
public class MenuCotacoes {

    private final CotacaoService cotacaoService;
    private final CriptomoedaService criptomoedaService;
    private final Console console;

    public MenuCotacoes(CotacaoService cotacaoService, CriptomoedaService criptomoedaService, Console console) {
        this.cotacaoService = cotacaoService;
        this.criptomoedaService = criptomoedaService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "COTAÇÕES", List.of(
                    "Inserir cotação (UC-17)",
                    "Listar cotações (UC-18)",
                    "Alterar cotação (UC-19)",
                    "Remover cotação (UC-20)"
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
        Criptomoeda cripto = selecionarCriptomoeda("Selecione a criptomoeda");
        if (cripto == null) return;
        BigDecimal preco = console.lerDecimal("Preço (>= 0):");
        LocalDateTime dataHora = console.lerDataHoraOpcional("Data/hora (dd/MM/yyyy HH:mm, Enter para agora):");
        PrecoHistorico criado = cotacaoService.inserir(cripto.getId(), preco, dataHora);
        console.getOut().println("Cotação registrada com ID " + criado.getId() + ".");
    }

    private void listar() {
        Long criptoId = null;
        if (console.confirmar("Filtrar por criptomoeda")) {
            Criptomoeda cripto = selecionarCriptomoeda("Selecione a criptomoeda");
            if (cripto == null) return;
            criptoId = cripto.getId();
        }
        LocalDateTime de = console.lerDataHoraOpcional("Data inicial (dd/MM/yyyy HH:mm, Enter para ignorar):");
        LocalDateTime ate = console.lerDataHoraOpcional("Data final (dd/MM/yyyy HH:mm, Enter para ignorar):");
        List<PrecoHistorico> cotacoes = cotacaoService.listarHistorico(criptoId, de, ate);
        if (cotacoes.isEmpty()) {
            console.getOut().println("Nenhuma cotação encontrada.");
            return;
        }
        List<List<String>> linhas = cotacoes.stream()
                .map(p -> List.of(
                        String.valueOf(p.getId()),
                        p.getCriptomoeda() != null ? p.getCriptomoeda().getSimbolo() + " (" + p.getCriptomoeda().getId() + ")" : "-",
                        UiUtils.formatarEth(p.getPreco()),
                        UiUtils.formatarDataHora(p.getDataHora())))
                .toList();
        console.imprimirTabela(List.of("ID", "Criptomoeda", "Preço", "Data/Hora"), linhas);
    }

    private void alterar() {
        PrecoHistorico cotacao = selecionarCotacao("Selecione a cotação a alterar");
        if (cotacao == null) return;
        console.getOut().println("Cotação atual: " + UiUtils.formatarEth(cotacao.getPreco())
                + " em " + UiUtils.formatarDataHora(cotacao.getDataHora()));
        BigDecimal novoPreco = console.lerDecimal("Novo preço:");
        LocalDateTime novaData = console.lerDataHoraOpcional("Nova data/hora (Enter para manter):");
        PrecoHistorico alterada = cotacaoService.alterar(cotacao.getId(), novoPreco, novaData);
        console.getOut().println("Cotação " + alterada.getId() + " alterada com sucesso.");
    }

    private void remover() {
        PrecoHistorico cotacao = selecionarCotacao("Selecione a cotação a remover");
        if (cotacao == null) return;
        console.getOut().println("Cotação: ID " + cotacao.getId() + ", "
                + (cotacao.getCriptomoeda() != null ? cotacao.getCriptomoeda().getSimbolo() : "-")
                + ", preço " + UiUtils.formatarEth(cotacao.getPreco())
                + ", " + UiUtils.formatarDataHora(cotacao.getDataHora()));
        if (console.confirmar("Confirma a exclusão da cotação")) {
            cotacaoService.remover(cotacao.getId());
            console.getOut().println("Cotação removida com sucesso.");
        } else {
            console.getOut().println("Exclusão cancelada.");
        }
    }

    private Criptomoeda selecionarCriptomoeda(String titulo) {
        List<Criptomoeda> criptos = criptomoedaService.listar();
        if (criptos.isEmpty()) {
            console.getOut().println("Não há criptomoedas cadastradas.");
            return null;
        }
        List<String> opcoes = criptos.stream()
                .map(c -> c.getId() + " - " + c.getSimbolo() + " (" + c.getNome() + ")")
                .toList();
        return criptos.get(console.escolherOpcao(titulo, opcoes) - 1);
    }

    private PrecoHistorico selecionarCotacao(String titulo) {
        List<PrecoHistorico> cotacoes = cotacaoService.listarHistorico(null, null, null);
        if (cotacoes.isEmpty()) {
            console.getOut().println("Não há cotações cadastradas.");
            return null;
        }
        List<String> opcoes = cotacoes.stream()
                .map(p -> p.getId() + " - " + (p.getCriptomoeda() != null ? p.getCriptomoeda().getSimbolo() : "-")
                        + " " + UiUtils.formatarEth(p.getPreco()) + " (" + UiUtils.formatarDataHora(p.getDataHora()) + ")")
                .toList();
        return cotacoes.get(console.escolherOpcao(titulo, opcoes) - 1);
    }
}
