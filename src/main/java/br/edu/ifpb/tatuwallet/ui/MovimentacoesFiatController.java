package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.MovimentacaoFiat;
import br.edu.ifpb.tatuwallet.model.NaturezaMovimentacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Interface para os casos de uso UC-21 a UC-24. */
public class MovimentacoesFiatController implements TelaController {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @FXML private ComboBox<Usuario> seletorUsuario;
    @FXML private ComboBox<NaturezaMovimentacao> seletorNatureza;
    @FXML private TextField campoValor;
    @FXML private Button botaoSalvar;
    @FXML private Button botaoRecarregar;
    @FXML private Button botaoCancelarEdicao;
    @FXML private Label rotuloStatus;
    @FXML private Label rotuloResumo;
    @FXML private TableView<MovimentacaoFiat> tabelaMovimentacoes;
    @FXML private TableColumn<MovimentacaoFiat, Long> colunaId;
    @FXML private TableColumn<MovimentacaoFiat, String> colunaUsuario;
    @FXML private TableColumn<MovimentacaoFiat, BigDecimal> colunaValor;
    @FXML private TableColumn<MovimentacaoFiat, String> colunaNatureza;
    @FXML private TableColumn<MovimentacaoFiat, String> colunaDataHora;
    @FXML private TableColumn<MovimentacaoFiat, Void> colunaAcoes;

    private AplicacaoController aplicacao;
    private List<Usuario> usuarios = List.of();
    private MovimentacaoFiat edicao;
    private boolean ocupado;

    @FXML public void initialize() {
        seletorUsuario.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Usuario u) { return u == null ? "" : u.getNome() + " · " + u.getEmail(); }
            @Override public Usuario fromString(String texto) { return null; }
        });
        seletorNatureza.getItems().setAll(NaturezaMovimentacao.values());
        colunaId.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        colunaUsuario.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getUsuario() == null ? "—" : c.getValue().getUsuario().getNome()));
        colunaValor.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getValor()));
        colunaValor.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal valor, boolean vazio) {
                super.updateItem(valor, vazio);
                setText(vazio || valor == null ? null : "R$ " + valor.toPlainString());
            }
        });
        colunaNatureza.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getNatureza().name()));
        colunaDataHora.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(formatarData(c.getValue().getDataHora())));
        colunaAcoes.setCellFactory(c -> criarAcoes());
        tabelaMovimentacoes.setRowFactory(t -> new TableRow<>() {
            @Override protected void updateItem(MovimentacaoFiat m, boolean vazio) {
                super.updateItem(m, vazio);
                getStyleClass().removeAll("mov-aporte", "mov-retirada");
                if (!vazio && m != null && m.getNatureza() != null)
                    getStyleClass().add(m.getNatureza() == NaturezaMovimentacao.APORTE ? "mov-aporte" : "mov-retirada");
            }
        });
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }
    @Override public void aoAbrir() { carregar(); }

    @FXML private void aoRecarregar() { carregar(); }

    private void carregar() {
        if (ocupado || aplicacao == null) return;
        executar("Carregando movimentações do PostgreSQL...", () -> {
            List<Usuario> listaUsuarios = aplicacao.getContexto().getUsuarioService().listar();
            List<MovimentacaoFiat> listaMovimentacoes = aplicacao.getContexto().getMovimentacaoFiatService().listar(null, null, null, null);
            return new Dados(listaUsuarios, listaMovimentacoes);
        }, dados -> {
            usuarios = dados.usuarios();
            Usuario selecionado = seletorUsuario.getValue();
            seletorUsuario.getItems().setAll(usuarios);
            if (selecionado != null) usuarios.stream().filter(u -> u.getId().equals(selecionado.getId())).findFirst().ifPresent(seletorUsuario::setValue);
            tabelaMovimentacoes.getItems().setAll(dados.movimentacoes());
            rotuloResumo.setText(dados.movimentacoes().size() + " movimentação(ões)");
            if (usuarios.isEmpty()) status("Cadastre um usuário antes de registrar movimentações.", "texto-mudo");
        });
    }

    @FXML private void aoSalvar() {
        if (ocupado) return;
        Usuario usuario = seletorUsuario.getValue();
        NaturezaMovimentacao natureza = seletorNatureza.getValue();
        BigDecimal valor;
        try {
            if (usuario == null) throw new IllegalArgumentException("Selecione um usuário.");
            if (natureza == null) throw new IllegalArgumentException("Selecione a natureza da movimentação.");
            String texto = campoValor.getText() == null ? "" : campoValor.getText().trim();
            if (texto.isBlank()) throw new IllegalArgumentException("Informe o valor.");
            valor = new BigDecimal(texto.replace(',', '.'));
            if (valor.signum() <= 0) throw new IllegalArgumentException("O valor deve ser maior que zero.");
        } catch (RuntimeException e) { Dialogos.erro(janela(), "Dados inválidos", e); return; }

        BigDecimal valorFinal = valor;
        if (edicao == null) {
            executar("Registrando movimentação...", () -> aplicacao.getContexto().getMovimentacaoFiatService().inserir(usuario.getId(), valorFinal, natureza),
                    m -> { limparFormulario(); status("Movimentação registrada com sucesso.", "texto-ok"); carregar(); });
        } else {
            executar("Atualizando movimentação...", () -> aplicacao.getContexto().getMovimentacaoFiatService().alterar(edicao.getId(), valorFinal, natureza),
                    m -> { limparFormulario(); status("Movimentação atualizada. Usuário e data/hora originais foram preservados.", "texto-ok"); carregar(); });
        }
    }

    private TableCell<MovimentacaoFiat, Void> criarAcoes() {
        Button editar = new Button("Editar"); editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        Button remover = new Button("Excluir"); remover.getStyleClass().addAll("btn-danger", "botao-acao");
        HBox botoes = new HBox(8, editar, remover);
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                TableRow<MovimentacaoFiat> linha = getTableRow();
                MovimentacaoFiat m = vazio || linha == null ? null : linha.getItem();
                if (m == null) { setGraphic(null); return; }
                editar.setOnAction(e -> iniciarEdicao(m));
                remover.setOnAction(e -> confirmarRemocao(m));
                setGraphic(botoes);
            }
        };
    }

    private void iniciarEdicao(MovimentacaoFiat m) {
        edicao = m;
        usuarios.stream().filter(u -> u.getId().equals(m.getUsuario().getId())).findFirst().ifPresent(seletorUsuario::setValue);
        seletorUsuario.setDisable(true);
        campoValor.setText(m.getValor().toPlainString());
        seletorNatureza.setValue(m.getNatureza());
        botaoSalvar.setText("Salvar alterações");
        botaoCancelarEdicao.setVisible(true); botaoCancelarEdicao.setManaged(true);
    }

    private void confirmarRemocao(MovimentacaoFiat m) {
        if (ocupado || !Dialogos.confirmar(janela(), "Remover movimentação", "Remover a movimentação " + m.getId() + " de R$ " + m.getValor().toPlainString() + "? Esta ação não pode ser desfeita.")) return;
        executar("Removendo movimentação...", () -> { aplicacao.getContexto().getMovimentacaoFiatService().remover(m.getId()); return Boolean.TRUE; }, ok -> { status("Movimentação removida.", "texto-ok"); carregar(); });
    }

    @FXML private void aoCancelarEdicao() { limparFormulario(); status("Edição cancelada.", "texto-mudo"); }

    private void limparFormulario() {
        edicao = null; seletorUsuario.setDisable(false); seletorUsuario.setValue(null);
        campoValor.clear(); seletorNatureza.setValue(null); botaoSalvar.setText("Registrar aporte/retirada");
        botaoCancelarEdicao.setVisible(false); botaoCancelarEdicao.setManaged(false);
    }

    private <T> void executar(String mensagem, Operacao<T> operacao, java.util.function.Consumer<T> sucesso) {
        ocupado = true; bloquear(true); status(mensagem, "texto-mudo");
        javafx.concurrent.Task<T> task = new javafx.concurrent.Task<>() {
            @Override protected T call() throws Exception { return operacao.executar(); }
        };
        task.setOnSucceeded(e -> { ocupado = false; bloquear(false); sucesso.accept(task.getValue()); });
        task.setOnFailed(e -> { ocupado = false; bloquear(false); Throwable erro = task.getException(); status(Dialogos.mensagemDeErro(erro), "texto-erro"); Dialogos.erro(janela(), "Operação de movimentação", erro); });
        Thread thread = new Thread(task, "movimentacoes-fiat-ui"); thread.setDaemon(true); thread.start();
    }

    private void bloquear(boolean valor) { botaoSalvar.setDisable(valor); botaoRecarregar.setDisable(valor); tabelaMovimentacoes.setDisable(valor); seletorUsuario.setDisable(valor || edicao != null); seletorNatureza.setDisable(valor); campoValor.setDisable(valor); }
    private String formatarData(LocalDateTime data) { return data == null ? "—" : DATA.format(data); }
    private void status(String texto, String classe) { rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo"); rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto); }
    private Window janela() { return tabelaMovimentacoes.getScene() == null ? null : tabelaMovimentacoes.getScene().getWindow(); }
    private record Dados(List<Usuario> usuarios, List<MovimentacaoFiat> movimentacoes) { }
    @FunctionalInterface private interface Operacao<T> { T executar() throws Exception; }
}