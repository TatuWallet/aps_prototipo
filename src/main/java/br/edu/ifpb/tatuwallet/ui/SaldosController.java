package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.RpcException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.Saldo;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Interface de consulta on-chain e gestão dos snapshots locais de saldo. */
public class SaldosController implements TelaController {
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Locale LOCALE_BR = Locale.forLanguageTag("pt-BR");

    @FXML private ComboBox<Carteira> seletorCarteira;
    @FXML private Label valorOnChain, detalheOnChain, rotuloResumo, rotuloStatus;
    @FXML private TableView<Saldo> tabelaSnapshots;
    @FXML private TableColumn<Saldo, String> colunaCarteira, colunaAtivo;
    @FXML private TableColumn<Saldo, BigDecimal> colunaValor;
    @FXML private TableColumn<Saldo, String> colunaDataHora;
    @FXML private TableColumn<Saldo, Void> colunaAcoes;
    @FXML private Button botaoAtualizar, botaoConsultar, botaoRegistrar;

    private AplicacaoController aplicacao;
    private boolean carregando;
    private long versaoOperacao;

    @FXML public void initialize() {
        seletorCarteira.setCellFactory(lista -> new ListCell<>() {
            @Override protected void updateItem(Carteira carteira, boolean vazio) {
                super.updateItem(carteira, vazio);
                setText(vazio || carteira == null ? null : rotuloCarteira(carteira));
            }
        });
        seletorCarteira.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Carteira carteira, boolean vazio) {
                super.updateItem(carteira, vazio);
                setText(vazio || carteira == null ? null : rotuloCarteira(carteira));
            }
        });
        colunaCarteira.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(rotuloCarteira(d.getValue().getCarteira())));
        colunaAtivo.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getAtivo()));
        colunaValor.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getValorEth()));
        colunaValor.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal valor, boolean vazio) {
                super.updateItem(valor, vazio);
                setText(vazio || valor == null ? null : formatarEth(valor));
            }
        });
        colunaDataHora.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(
                d.getValue().getDataHora() == null ? "—" : d.getValue().getDataHora().format(FORMATO_DATA)));
        colunaAcoes.setCellFactory(c -> criarAcoes());
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }
    @Override public void aoAbrir() { carregarCarteirasESnapshots(); }

    @FXML private void aoAtualizar() { carregarCarteirasESnapshots(); }
    @FXML private void aoConsultar() {
        Carteira carteira = carteiraSelecionada();
        if (carteira == null || carregando) return;
        executar("Consulta ao Anvil", () -> aplicacao.getContexto().getSaldoService().consultarSaldoOnChain(carteira.getId()), saldo -> {
            valorOnChain.setText(formatarEth(saldo) + " ETH");
            detalheOnChain.setText("Saldo atual consultado no Anvil para " + rotuloCarteira(carteira) + ". Nenhum snapshot foi gravado.");
            status("Consulta on-chain concluída. O histórico local não foi alterado.", "texto-ok");
        });
    }
    @FXML private void aoRegistrar() {
        Carteira carteira = carteiraSelecionada();
        if (carteira == null || carregando) return;
        executar("Registro de snapshot", () -> aplicacao.getContexto().getSaldoService().registrarSnapshot(carteira.getId()), saldo -> {
            valorOnChain.setText(formatarEth(saldo.getValorEth()) + " ETH");
            detalheOnChain.setText("Snapshot " + saldo.getId() + " registrado em " + saldo.getDataHora().format(FORMATO_DATA) + ".");
            status("Snapshot registrado com sucesso.", "texto-ok");
            carregarSnapshots();
        });
    }

    private void carregarCarteirasESnapshots() {
        if (carregando || aplicacao == null) return;
        executar("Carregamento", () -> new DadosIniciais(
                aplicacao.getContexto().getCarteiraService().listarPorUsuario(aplicacao.getContexto().getUsuarioAtivo().getId()),
                aplicacao.getContexto().getSaldoService().listar(null, null, null, null).stream()
                        .filter(s -> s.getCarteira().getUsuario().getId().equals(aplicacao.getContexto().getUsuarioAtivo().getId())).toList()), dados -> {
            Carteira anterior = seletorCarteira.getValue();
            seletorCarteira.getItems().setAll(dados.carteiras());
            if (anterior != null) seletorCarteira.getItems().stream().filter(anterior::equals).findFirst().ifPresent(seletorCarteira::setValue);
            tabelaSnapshots.getItems().setAll(dados.saldos());
            rotuloResumo.setText(dados.saldos().size() + " snapshot(s) histórico(s)");
            if (dados.carteiras().isEmpty()) status("Cadastre uma carteira antes de consultar ou registrar saldos.", "texto-mudo");
            else status("Carteiras e snapshots carregados do PostgreSQL.", "texto-mudo");
        });
    }

    private void carregarSnapshots() {
        executar("Listagem de snapshots", () -> aplicacao.getContexto().getSaldoService().listar(null, null, null, null).stream()
                .filter(s -> s.getCarteira().getUsuario().getId().equals(aplicacao.getContexto().getUsuarioAtivo().getId())).toList(), saldos -> {
            tabelaSnapshots.getItems().setAll(saldos);
            rotuloResumo.setText(saldos.size() + " snapshot(s) histórico(s)");
        });
    }

    private <T> void executar(String operacao, Acao<T> acao, Resultado<T> resultado) {
        carregando = true;
        definirBotoes(true);
        rotuloStatus.setText(operacao + " em andamento...");
        long versao = ++versaoOperacao;
        Task<T> tarefa = new Task<>() { @Override protected T call() throws Exception { return acao.executar(); } };
        tarefa.setOnSucceeded(e -> {
            if (versao != versaoOperacao || tabelaSnapshots.getScene() == null) return;
            carregando = false; definirBotoes(false); resultado.aceitar(tarefa.getValue());
        });
        tarefa.setOnFailed(e -> {
            if (versao != versaoOperacao || tabelaSnapshots.getScene() == null) return;
            carregando = false; definirBotoes(false);
            Throwable erro = tarefa.getException();
            String mensagem = mensagemSaldo(erro);
            status(mensagem, "texto-erro");
            if ("Carregamento".equals(operacao)) rotuloResumo.setText("Não foi possível carregar os dados.");
        });
        Thread thread = new Thread(tarefa, "saldos-" + operacao.toLowerCase(Locale.ROOT).replace(' ', '-'));
        thread.setDaemon(true); thread.start();
    }

    private TableCell<Saldo, Void> criarAcoes() {
        Button editar = new Button("Editar"), remover = new Button("Remover");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        remover.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox botoes = new HBox(6, editar, remover);
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                Saldo saldo = vazio ? null : getTableRow().getItem();
                if (saldo == null) setGraphic(null);
                else {
                    editar.setOnAction(e -> editar(saldo));
                    remover.setOnAction(e -> remover(saldo));
                    setGraphic(botoes);
                }
            }
        };
    }

    private void editar(Saldo saldo) {
        TextInputDialog dialogo = new TextInputDialog(saldo.getValorEth().toPlainString());
        dialogo.setTitle("Alterar snapshot"); dialogo.setHeaderText("Snapshot " + saldo.getId());
        dialogo.setContentText("Novo valor em ETH:");
        dialogo.initOwner(janela());
        dialogo.showAndWait().ifPresent(texto -> {
            try {
                BigDecimal valor = new BigDecimal(texto.trim().replace(',', '.'));
                executar("Alteração de snapshot", () -> aplicacao.getContexto().getSaldoService().alterar(saldo.getId(), valor), atualizado -> {
                    status("Snapshot atualizado com sucesso.", "texto-ok"); carregarSnapshots();
                });
            } catch (NumberFormatException e) { status("Informe um valor ETH válido usando números e ponto ou vírgula decimal.", "texto-erro"); }
        });
    }

    private void remover(Saldo saldo) {
        if (carregando || !Dialogos.confirmar(janela(), "Remover snapshot", "O snapshot " + saldo.getId()
                + " será removido do histórico local. Esta ação não altera o saldo na blockchain. Deseja continuar?")) return;
        executar("Remoção de snapshot", () -> { aplicacao.getContexto().getSaldoService().remover(saldo.getId()); return saldo.getId(); }, id -> {
            status("Snapshot removido do histórico local.", "texto-ok"); carregarSnapshots();
        });
    }

    private Carteira carteiraSelecionada() {
        Carteira carteira = seletorCarteira.getValue();
        if (carteira == null) status("Selecione uma carteira para continuar.", "texto-erro");
        return carteira;
    }

    private void definirBotoes(boolean desabilitado) {
        botaoAtualizar.setDisable(desabilitado); botaoConsultar.setDisable(desabilitado);
        botaoRegistrar.setDisable(desabilitado); seletorCarteira.setDisable(desabilitado);
    }
    private void status(String texto, String classe) {
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto);
    }
    private Window janela() { return tabelaSnapshots.getScene() == null ? null : tabelaSnapshots.getScene().getWindow(); }
    private static String formatarEth(BigDecimal valor) { return valor.stripTrailingZeros().toPlainString(); }
    private static String rotuloCarteira(Carteira carteira) {
        if (carteira == null) return "—";
        String nome = carteira.getApelido() == null || carteira.getApelido().isBlank() ? "Carteira" : carteira.getApelido();
        String endereco = carteira.getEndereco();
        return nome + " · " + (endereco == null || endereco.length() < 14 ? endereco : endereco.substring(0, 8) + "…" + endereco.substring(endereco.length() - 4));
    }
    private static String mensagemSaldo(Throwable erro) {
        if (erro instanceof AnvilIndisponivelException) return "Não foi possível conectar ao Anvil. Verifique o nó e a variável ANVIL_URL.";
        if (erro instanceof RpcException) return "O Anvil recusou a consulta JSON-RPC: " + erro.getMessage();
        return Dialogos.mensagemDeErro(erro);
    }

    @FunctionalInterface private interface Acao<T> { T executar() throws Exception; }
    @FunctionalInterface private interface Resultado<T> { void aceitar(T valor); }
    private record DadosIniciais(List<Carteira> carteiras, List<Saldo> saldos) { }
}