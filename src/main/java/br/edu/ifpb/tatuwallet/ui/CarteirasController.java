package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.VinculosCarteira;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.util.List;

public class CarteirasController implements TelaController {
    @FXML private TableView<Carteira> tabelaCarteiras;
    @FXML private TableColumn<Carteira, Long> colunaId;
    @FXML private TableColumn<Carteira, String> colunaProprietario, colunaEndereco, colunaApelido;
    @FXML private TableColumn<Carteira, TipoCarteira> colunaTipo;
    @FXML private TableColumn<Carteira, Void> colunaAcoes;
    @FXML private Label rotuloResumo, rotuloStatus;
    @FXML private Button botaoNovo;
    private AplicacaoController aplicacao;
    private boolean carregando;

    @FXML public void initialize() {
        colunaId.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getId()));
        colunaProprietario.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getUsuario().getNome()));
        colunaEndereco.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getEndereco()));
        colunaTipo.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getTipo()));
        colunaApelido.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getApelido()));
        colunaEndereco.setCellFactory(c -> new TableCell<>() {
            private final Label texto = new Label();
            private final Button copiar = new Button("Copiar");
            private final HBox caixa = new HBox(6, texto, copiar);
            { texto.setMaxWidth(170); texto.setStyle("-fx-text-overrun: ellipsis;"); copiar.setOnAction(e -> {
                Carteira carteira = getTableView().getItems().get(getIndex());
                ClipboardContent conteudo = new ClipboardContent();
                conteudo.putString(carteira.getEndereco());
                Clipboard.getSystemClipboard().setContent(conteudo);
            }); }
            @Override protected void updateItem(String valor, boolean vazio) {
                super.updateItem(valor, vazio);
                if (vazio || valor == null) setGraphic(null);
                else { texto.setText(valor); texto.setTooltip(new Tooltip(valor)); setGraphic(caixa); }
            }
        });
        colunaAcoes.setCellFactory(c -> criarAcoes());
        tabelaCarteiras.getSortOrder().add(colunaId);
    }
    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }
    @Override public void aoAbrir() { carregar(); }

    private void carregar() {
        if (carregando || aplicacao == null) return;
        carregando = true; botaoNovo.setDisable(true); rotuloResumo.setText("Carregando carteiras do PostgreSQL...");
        Task<List<Carteira>> tarefa = new Task<>() {
            @Override protected List<Carteira> call() { return aplicacao.getContexto().getCarteiraService().listar(); }
        };
        tarefa.setOnSucceeded(e -> {
            carregando = false; botaoNovo.setDisable(false);
            List<Carteira> itens = tarefa.getValue(); tabelaCarteiras.getItems().setAll(itens);
            rotuloResumo.setText(itens.isEmpty() ? "Nenhuma carteira cadastrada." : itens.size() + " carteira(s) cadastrada(s).");
        });
        tarefa.setOnFailed(e -> { carregando = false; botaoNovo.setDisable(false); rotuloResumo.setText("Falha ao carregar carteiras."); status(Dialogos.mensagemDeErro(tarefa.getException()), "texto-erro"); });
        Thread thread = new Thread(tarefa, "carteiras-listagem"); thread.setDaemon(true); thread.start();
    }
    @FXML private void aoCadastrar() { abrirDialogo(null); }
    private void abrirDialogo(Carteira existente) {
        if (carregando) return;
        try {
            List<Usuario> usuarios = aplicacao.getContexto().getUsuarioService().listar();
            if (existente == null && usuarios.isEmpty()) {
                Alert alerta = new Alert(Alert.AlertType.INFORMATION, "Cadastre um usuário antes de criar uma carteira.", ButtonType.OK);
                alerta.setTitle("Nenhum usuário");
                if (janela() != null) alerta.initOwner(janela());
                alerta.showAndWait();
                return;
            }
            new CarteiraDialog(janela(), existente, usuarios).showAndWait().ifPresent(dados -> salvar(existente, dados));
        } catch (Exception e) { Dialogos.erro(janela(), "Falha ao abrir formulário", e); }
    }
    private void salvar(Carteira existente, CarteiraDialog.Dados dados) {
        try {
            if (existente == null) aplicacao.getContexto().getCarteiraService().inserir(dados.usuario().getId(), dados.endereco(), dados.tipo(), dados.apelido());
            else aplicacao.getContexto().getCarteiraService().alterar(existente.getId(), dados.tipo(), dados.apelido());
            status(existente == null ? "Carteira cadastrada com sucesso." : "Carteira atualizada com sucesso.", "texto-ok");
        } catch (Exception e) { Dialogos.erro(janela(), "Falha ao salvar carteira", e); status(Dialogos.mensagemDeErro(e), "texto-erro"); }
        carregar();
    }
    private void remover(Carteira carteira) {
        if (carregando) return;
        try {
            VinculosCarteira vinculos = aplicacao.getContexto().getCarteiraService().vinculos(carteira.getId());
            String aviso = "A carteira " + carteira.getEndereco() + " será removida.\n\nVínculos existentes: "
                    + vinculos.snapshots() + " snapshot(s) e " + vinculos.transacoes() + " transação(ões).\n"
                    + "Os registros vinculados também serão removidos. Deseja continuar?";
            if (!Dialogos.confirmar(janela(), "Remover carteira", aviso)) return;
            aplicacao.getContexto().getCarteiraService().remover(carteira.getId());
            status("Carteira removida com sucesso.", "texto-ok");
        } catch (Exception e) { Dialogos.erro(janela(), "Falha ao remover carteira", e); status(Dialogos.mensagemDeErro(e), "texto-erro"); }
        carregar();
    }
    private TableCell<Carteira, Void> criarAcoes() {
        Button editar = new Button("Editar"), excluir = new Button("Excluir");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao"); excluir.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox botoes = new HBox(8, editar, excluir);
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio); Carteira c = vazio ? null : getTableRow().getItem();
                if (c == null) setGraphic(null); else { editar.setOnAction(e -> abrirDialogo(c)); excluir.setOnAction(e -> remover(c)); setGraphic(botoes); }
            }
        };
    }
    private void status(String texto, String classe) { rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo"); rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto); }
    private Window janela() { return tabelaCarteiras.getScene() == null ? null : tabelaCarteiras.getScene().getWindow(); }
}