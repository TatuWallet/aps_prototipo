package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.TransacaoService;
import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Menu de casos de uso de transações (UC-13 a UC-16).
 */
public class MenuTransacoes {

    private final TransacaoService transacaoService;
    private final CarteiraService carteiraService;
    private final Console console;

    public MenuTransacoes(TransacaoService transacaoService, CarteiraService carteiraService, Console console) {
        this.transacaoService = transacaoService;
        this.carteiraService = carteiraService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "TRANSAÇÕES", List.of(
                    "Enviar transação (UC-13)",
                    "Ver histórico por carteira (UC-14)",
                    "Atualizar transações pendentes (UC-16)",
                    "Remover registro local"
            ));
            switch (opcao) {
                case 1 -> UiUtils.executar(console, this::enviar);
                case 2 -> UiUtils.executar(console, this::historico);
                case 3 -> UiUtils.executar(console, this::atualizarPendentes);
                case 4 -> UiUtils.executar(console, this::removerRegistro);
                default -> { }
            }
        } while (opcao != 0);
    }

    private void enviar() {
        Carteira origem = selecionarCarteira("Selecione a carteira de origem");
        if (origem == null) return;
        String destino = console.lerTexto("Endereço de destino (0x...):");
        BigDecimal valor = console.lerDecimal("Valor em ETH:");
        try {
            Transacao tx = transacaoService.enviar(origem.getId(), destino, valor);
            console.getOut().println("Transação enviada com sucesso.");
            console.getOut().println("  Hash: " + (tx.getHash() != null ? tx.getHash() : "-"));
            console.getOut().println("  Status: " + (tx.getStatus() != null ? tx.getStatus().name() : "-"));
        } catch (SaldoInsuficienteException e) {
            console.getOut().println("Erro: " + e.getMessage());
        }
    }

    private void historico() {
        Carteira carteira = selecionarCarteira("Selecione a carteira para ver o histórico");
        if (carteira == null) return;
        List<Transacao> transacoes = transacaoService.listarHistorico(carteira.getId());
        if (transacoes.isEmpty()) {
            console.getOut().println("Nenhuma transação encontrada para esta carteira.");
            return;
        }
        String enderecoCarteira = carteira.getEndereco() == null ? "" : carteira.getEndereco().toLowerCase();
        List<List<String>> linhas = transacoes.stream()
                .map(t -> {
                    String origemEnd = t.getCarteiraOrigem() != null ? t.getCarteiraOrigem().getEndereco() : null;
                    boolean ehOrigem = origemEnd != null && origemEnd.toLowerCase().equals(enderecoCarteira);
                    String papel = ehOrigem ? "ORIGEM" : "DESTINO";
                    return List.of(
                            String.valueOf(t.getId()),
                            UiUtils.abreviarHash(t.getHash()),
                            UiUtils.formatarEth(t.getValorEth()),
                            UiUtils.formatarDataHora(t.getDataHora()),
                            t.getStatus() != null ? t.getStatus().name() : "-",
                            papel);
                })
                .toList();
        console.imprimirTabela(List.of("ID", "Hash", "Valor (ETH)", "Data/Hora", "Status", "Papel"), linhas);
    }

    private void atualizarPendentes() {
        int mudaram = transacaoService.atualizarPendentes();
        console.getOut().println(mudaram + " transação(ões) mudaram de status.");
    }

    private void removerRegistro() {
        Carteira carteira = selecionarCarteira("Selecione a carteira para localizar a transação");
        if (carteira == null) return;
        List<Transacao> transacoes = transacaoService.listarHistorico(carteira.getId());
        if (transacoes.isEmpty()) {
            console.getOut().println("Nenhuma transação encontrada para esta carteira.");
            return;
        }
        List<String> opcoes = transacoes.stream()
                .map(t -> t.getId() + " - " + UiUtils.abreviarHash(t.getHash())
                        + " " + UiUtils.formatarEth(t.getValorEth()) + " ETH " + t.getStatus().name())
                .toList();
        Transacao selecionada = transacoes.get(console.escolherOpcao("Selecione a transação a remover", opcoes) - 1);
        console.getOut().println("Transação: ID " + selecionada.getId() + ", hash " + selecionada.getHash());
        console.getOut().println("A remoção apaga apenas o registro local; a transação on-chain é irreversível.");
        if (console.confirmar("Confirma a exclusão do registro local")) {
            transacaoService.removerRegistro(selecionada.getId());
            console.getOut().println("Registro local removido com sucesso.");
        } else {
            console.getOut().println("Exclusão cancelada.");
        }
    }

    private Carteira selecionarCarteira(String titulo) {
        List<Carteira> carteiras = carteiraService.listar();
        if (carteiras.isEmpty()) {
            console.getOut().println("Não há carteiras cadastradas.");
            return null;
        }
        List<String> opcoes = carteiras.stream()
                .map(c -> c.getId() + " - " + c.getEndereco() + " (" + c.getTipo().name() + ")")
                .toList();
        return carteiras.get(console.escolherOpcao(titulo, opcoes) - 1);
    }
}
