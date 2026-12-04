package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Tela JavaFX do envio e acompanhamento de transações. */
public class TransacoesController implements TelaController {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    @FXML private ComboBox<Carteira> seletorOrigem;
    @FXML private ComboBox<Carteira> filtroCarteira;
    @FXML private TextField campoDestino;
    @FXML private TextField campoValor;
    @FXML private Button botaoEnviar;
    @FXML private Button botaoAtualizarPendentes;
    @FXML private Button botaoRecarregar;
    @FXML private TableView<Transacao> tabelaTransacoes;
    @FXML private TableColumn<Transacao, String> colunaHash;
    @FXML private TableColumn<Transacao, BigDecimal> colunaValor;
    @FXML private TableColumn<Transacao, String> colunaDataHora;
    @FXML private TableColumn<Transacao, String> colunaStatus;
    @FXML private TableColumn<Transacao, String> colunaPapel;
    @FXML private TableColumn<Transacao, Void> colunaAcoes;
    @FXML private Label rotuloStatus;
    @FXML private Label rotuloResumo;

    private AplicacaoController aplicacao;
    private List<Carteira> carteiras = List.of();
    private List<Carteira> carteirasDoHistorico = List.of();
    private boolean ocupado;

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }
    @Override public void aoAbrir() { configurarTabela(); carregarCarteirasEHistorico(); }

    private void configurarTabela() {
        campoDestino.getStyleClass().add("monoespacado");
        seletorOrigem.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Carteira carteira) { return rotuloCarteira(carteira); }
            @Override public Carteira fromString(String texto) { return null; }
        });
        filtroCarteira.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Carteira carteira) { return rotuloCarteira(carteira); }
            @Override public Carteira fromString(String texto) { return null; }
        });
        colunaHash.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(abreviar(c.getValue().getHash())));
        colunaHash.setCellFactory(c -> new TableCell<>() {
            { getStyleClass().add("monoespacado"); }

            @Override protected void updateItem(String texto, boolean vazio) {
                super.updateItem(texto, vazio);
                Transacao t = vazio ? null : getTableRow().getItem();
                setText(t == null ? null : texto);
                setTooltip(t == null ? null : new javafx.scene.control.Tooltip(t.getHash()));
                setOnMouseClicked(e -> { if (t != null) copiarHash(t.getHash()); });
            }
        });
        colunaValor.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getValorEth()));
        colunaValor.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal v, boolean vazio) { super.updateItem(v, vazio); setText(vazio || v == null ? null : v.toPlainString()); }
        });
        colunaDataHora.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getDataHora() == null ? "—" : DATA.format(c.getValue().getDataHora())));
        colunaStatus.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStatus().name()));
        colunaPapel.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().identificarPapel(carteirasDoHistorico).name()));
        Indicadores.usarEm(colunaStatus);
        Indicadores.usarEm(colunaPapel);
        colunaAcoes.setCellFactory(c -> criarAcaoRemover());
        filtroCarteira.setOnAction(e -> carregarHistorico());
    }

    @FXML private void aoRecarregar() { carregarCarteirasEHistorico(); }

    private void carregarCarteirasEHistorico() {
        executar("Carregando carteiras e histórico...", () -> {
            List<Carteira> lista = aplicacao.getContexto().getCarteiraService().listarPorUsuario(aplicacao.getContexto().getUsuarioAtivo().getId());
            return lista;
        }, lista -> {
            carteiras = lista;
            Carteira filtroAnterior = filtroCarteira.getValue();
            seletorOrigem.getItems().setAll(lista.stream().filter(c -> c.getTipo() == TipoCarteira.CRIADA).toList());
            filtroCarteira.getItems().setAll(lista);
            if (filtroAnterior != null) filtroCarteira.getItems().stream().filter(c -> c.getId().equals(filtroAnterior.getId())).findFirst().ifPresent(filtroCarteira::setValue);
            carregarHistorico();
            if (lista.isEmpty()) status("Cadastre uma carteira antes de enviar ETH.", "texto-mudo");
            else if (seletorOrigem.getItems().isEmpty()) {
                status("Somente carteiras criadas no Anvil podem enviar ETH.", "texto-mudo");
            }
        });
    }

    private void carregarHistorico() {
        if (ocupado) return;
        Carteira carteira = filtroCarteira.getValue();
        List<Carteira> consulta = carteira == null ? carteiras : List.of(carteira);
        executar("Atualizando histórico...", () -> {
            if (carteira != null) return aplicacao.getContexto().getTransacaoService().listarHistorico(carteira.getId());
            return consulta.stream().flatMap(c -> aplicacao.getContexto().getTransacaoService().listarHistorico(c.getId()).stream())
                    .distinct().sorted((a, b) -> compararData(a, b)).toList();
        }, itens -> {
            carteirasDoHistorico = consulta;
            tabelaTransacoes.getItems().setAll(itens);
            tabelaTransacoes.refresh();
            rotuloResumo.setText(itens.size() + " transação(ões)");
        });
    }

    @FXML private void aoEnviar() {
        if (ocupado) return;
        Carteira origem = seletorOrigem.getValue();
        String destino = campoDestino.getText() == null ? "" : campoDestino.getText().trim();
        BigDecimal valor;
        try {
            if (origem == null) throw new IllegalArgumentException("Selecione a carteira de origem.");
            valor = new BigDecimal(campoValor.getText().trim().replace(',', '.'));
            if (valor.signum() <= 0) throw new IllegalArgumentException("O valor deve ser maior que zero.");
            if (destino.isBlank()) throw new IllegalArgumentException("Informe o endereço de destino.");
        } catch (RuntimeException e) { Dialogos.erro(janela(), "Dados inválidos", e); return; }
        String resumo = "Origem: " + origem.getEndereco() + "\nDestino: " + destino + "\nValor: " + valor.toPlainString() + " ETH\n\nA transação é irreversível após ser enviada. Deseja continuar?";
        if (!Dialogos.confirmar(janela(), "Confirmar envio", resumo)) return;
        executar("Enviando transação ao Anvil...", () -> aplicacao.getContexto().getTransacaoService().enviar(origem.getId(), destino, valor), t -> {
            campoValor.clear(); campoDestino.clear();
            copiarHash(t.getHash());
            status("Transação enviada. Hash completo copiado: " + t.getHash() + " | Status: " + t.getStatus(), "texto-ok");
            carregarHistorico();
        });
    }

    @FXML private void aoAtualizarPendentes() {
        if (ocupado) return;
        executar("Consultando transações pendentes no Anvil...", () -> aplicacao.getContexto().getTransacaoService().atualizarPendentes(), quantidade -> {
            status(quantidade + " transação(ões) tiveram o status alterado.", "texto-ok");
            carregarHistorico();
        });
    }

    private <T> void executar(String mensagem, Tarefa<T> operacao, java.util.function.Consumer<T> sucesso) {
        ocupado = true; bloquear(true); status(mensagem, "texto-mudo");
        Task<T> task = new Task<>() { @Override protected T call() throws Exception { return operacao.executar(); } };
        task.setOnSucceeded(e -> { ocupado = false; bloquear(false); sucesso.accept(task.getValue()); });
        task.setOnFailed(e -> { ocupado = false; bloquear(false); Throwable erro = task.getException(); status(Dialogos.mensagemDeErro(erro), "texto-erro"); Dialogos.erro(janela(), "Operação de transação", erro); });
        Thread thread = new Thread(task, "transacoes-ui"); thread.setDaemon(true); thread.start();
    }

    private void bloquear(boolean valor) { botaoEnviar.setDisable(valor); botaoAtualizarPendentes.setDisable(valor); botaoRecarregar.setDisable(valor); seletorOrigem.setDisable(valor); filtroCarteira.setDisable(valor); }

    private TableCell<Transacao, Void> criarAcaoRemover() {
        Button remover = new Button("Excluir local"); remover.getStyleClass().addAll("btn-danger", "botao-acao");
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio); Transacao t = vazio ? null : getTableRow().getItem();
                if (t == null) setGraphic(null); else { remover.setOnAction(e -> remover(t)); setGraphic(remover); }
            }
        };
    }

    private void remover(Transacao t) {
        if (ocupado || !Dialogos.confirmar(janela(), "Remover registro local", "O registro " + t.getId() + " será apagado apenas deste banco. Isso não desfaz a transação na blockchain. Deseja continuar?")) return;
        executar("Removendo registro local...", () -> { aplicacao.getContexto().getTransacaoService().removerRegistro(t.getId()); return Boolean.TRUE; }, ok -> { status("Registro local removido. A blockchain não foi alterada.", "texto-ok"); carregarHistorico(); });
    }

    private void copiarHash(String hash) { ClipboardContent c = new ClipboardContent(); c.putString(hash); Clipboard.getSystemClipboard().setContent(c); status("Hash completo copiado para a área de transferência.", "texto-ok"); }
    private String rotuloCarteira(Carteira carteira) { if (carteira == null) return ""; String nome = carteira.getApelido() == null || carteira.getApelido().isBlank() ? "Carteira" : carteira.getApelido(); return nome + " · " + carteira.getEndereco(); }
    private String abreviar(String hash) { return hash == null || hash.length() < 18 ? hash : hash.substring(0, 10) + "…" + hash.substring(hash.length() - 8); }
    private int compararData(Transacao a, Transacao b) { if (a.getDataHora() == null) return b.getDataHora() == null ? 0 : -1; return b.getDataHora() == null ? 1 : b.getDataHora().compareTo(a.getDataHora()); }
    private void status(String texto, String classe) { rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo"); rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto); }
    private Window janela() { return tabelaTransacoes.getScene() == null ? null : tabelaTransacoes.getScene().getWindow(); }
    @FunctionalInterface private interface Tarefa<T> { T executar() throws Exception; }
}
