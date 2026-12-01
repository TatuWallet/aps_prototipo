package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.SaldoService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Menu de casos de uso de saldos (UC-09 a UC-12).
 */
public class MenuSaldos {

    private final SaldoService saldoService;
    private final CarteiraService carteiraService;
    private final Console console;

    public MenuSaldos(SaldoService saldoService, CarteiraService carteiraService, Console console) {
        this.saldoService = saldoService;
        this.carteiraService = carteiraService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "SALDOS", List.of(
                    "Registrar snapshot agora (UC-09)",
                    "Consultar saldo on-chain (sem gravar) (UC-10)",
                    "Listar snapshots (UC-11)",
                    "Alterar snapshot (UC-12)",
                    "Remover snapshot"
            ));
            switch (opcao) {
                case 1 -> UiUtils.executar(console, this::registrarSnapshot);
                case 2 -> UiUtils.executar(console, this::consultarOnChain);
                case 3 -> UiUtils.executar(console, this::listarSnapshots);
                case 4 -> UiUtils.executar(console, this::alterarSnapshot);
                case 5 -> UiUtils.executar(console, this::removerSnapshot);
                default -> { }
            }
        } while (opcao != 0);
    }

    private void registrarSnapshot() {
        Carteira carteira = selecionarCarteira("Selecione a carteira para registrar snapshot");
        if (carteira == null) return;
        Saldo saldo = saldoService.registrarSnapshot(carteira.getId());
        console.getOut().println("Snapshot registrado (ID " + saldo.getId() + "): "
                + UiUtils.formatarEth(saldo.getValorEth()) + " ETH em " + UiUtils.formatarDataHora(saldo.getDataHora()));
    }

    private void consultarOnChain() {
        Carteira carteira = selecionarCarteira("Selecione a carteira para consultar saldo on-chain");
        if (carteira == null) return;
        BigDecimal saldo = saldoService.consultarSaldoOnChain(carteira.getId());
        console.getOut().println("Saldo on-chain de " + carteira.getEndereco() + ": " + UiUtils.formatarEth(saldo) + " ETH");
    }

    private void listarSnapshots() {
        Long carteiraId = null;
        if (console.confirmar("Filtrar por carteira")) {
            Carteira carteira = selecionarCarteira("Selecione a carteira");
            if (carteira == null) return;
            carteiraId = carteira.getId();
        }
        String ativo = console.lerTextoOpcional("Filtro por ativo (Enter para todos, ex.: ETH):");
        LocalDateTime de = console.lerDataHoraOpcional("Data inicial (dd/MM/yyyy HH:mm, Enter para ignorar):");
        LocalDateTime ate = console.lerDataHoraOpcional("Data final (dd/MM/yyyy HH:mm, Enter para ignorar):");

        List<Saldo> saldos = saldoService.listar(carteiraId, ativo, de, ate);
        if (saldos.isEmpty()) {
            console.getOut().println("Nenhum snapshot encontrado.");
            return;
        }
        List<List<String>> linhas = saldos.stream()
                .map(s -> List.of(
                        String.valueOf(s.getId()),
                        String.valueOf(s.getCarteira() != null ? s.getCarteira().getId() : "-"),
                        s.getAtivo() != null ? s.getAtivo() : "-",
                        UiUtils.formatarEth(s.getValorEth()),
                        UiUtils.formatarDataHora(s.getDataHora())))
                .toList();
        console.imprimirTabela(List.of("ID", "Carteira", "Ativo", "Valor (ETH)", "Data/Hora"), linhas);
    }

    private void alterarSnapshot() {
        Saldo saldo = selecionarSnapshot("Selecione o snapshot a alterar");
        if (saldo == null) return;
        console.getOut().println("Snapshot atual: " + UiUtils.formatarEth(saldo.getValorEth()) + " ETH");
        BigDecimal novoValor = console.lerDecimal("Novo valor em ETH:");
        Saldo alterado = saldoService.alterar(saldo.getId(), novoValor);
        console.getOut().println("Snapshot " + alterado.getId() + " alterado para " + UiUtils.formatarEth(alterado.getValorEth()) + " ETH.");
    }

    private void removerSnapshot() {
        Saldo saldo = selecionarSnapshot("Selecione o snapshot a remover");
        if (saldo == null) return;
        console.getOut().println("Snapshot: ID " + saldo.getId() + ", carteira " + saldo.getCarteira().getId()
                + ", " + UiUtils.formatarEth(saldo.getValorEth()) + " ETH, " + UiUtils.formatarDataHora(saldo.getDataHora()));
        if (console.confirmar("Confirma a exclusão do snapshot")) {
            saldoService.remover(saldo.getId());
            console.getOut().println("Snapshot removido com sucesso.");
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

    private Saldo selecionarSnapshot(String titulo) {
        List<Saldo> saldos = saldoService.listar(null, null, null, null);
        if (saldos.isEmpty()) {
            console.getOut().println("Não há snapshots cadastrados.");
            return null;
        }
        List<String> opcoes = saldos.stream()
                .map(s -> s.getId() + " - carteira " + (s.getCarteira() != null ? s.getCarteira().getId() : "-")
                        + " " + UiUtils.formatarEth(s.getValorEth()) + " ETH (" + UiUtils.formatarDataHora(s.getDataHora()) + ")")
                .toList();
        return saldos.get(console.escolherOpcao(titulo, opcoes) - 1);
    }
}
