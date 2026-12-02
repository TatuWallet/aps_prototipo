package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.FavoritoComCotacao;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.util.List;

/** Interface JavaFX para os casos de uso de favoritos UC-25 a UC-28. */
public class FavoritosController implements TelaController {
    @FXML private ComboBox<Usuario> seletorUsuario;
    @FXML private ComboBox<Criptomoeda> seletorCriptomoeda;
    @FXML private Button botaoAtualizar, botaoSalvar, botaoCancelar;
    @FXML private Label rotuloResumo, rotuloStatus;
    @FXML private TableView<FavoritoComCotacao> tabelaFavoritos;
    @FXML private TableColumn<FavoritoComCotacao, Long> colunaId;
    @FXML private TableColumn<FavoritoComCotacao, String> colunaUsuario, colunaCriptomoeda, colunaSimbolo, colunaCotacao;
    @FXML private TableColumn<FavoritoComCotacao, Void> colunaAcoes;

    private AplicacaoController aplicacao;
    private Favorito edicao;
    private boolean ocupado;

    @FXML public void initialize() {
        seletorUsuario.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Usuario u) { return u == null ? "" : u.getId() + " · " + u.getNome() + " (" + u.getEmail() + ")"; }
            @Override public Usuario fromString(String texto) { return null; }
        });
        seletorCriptomoeda.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Criptomoeda c) { return c == null ? "" : c.getSimbolo() + " · " + c.getNome(); }
            @Override public Criptomoeda fromString(String texto) { return null; }
        });
        colunaId.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().favorito().getId()));
        colunaUsuario.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(nomeUsuario(c.getValue().favorito())));
        colunaCriptomoeda.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(nomeCripto(c.getValue().favorito())));
        colunaSimbolo.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(simbolo(c.getValue().favorito())));
        colunaCotacao.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().cotacaoAtual()
                .map(p -> p.getPreco().toPlainString()).orElse("Sem cotação")));
        colunaAcoes.setCellFactory(c -> criarAcoes());
        seletorUsuario.setOnAction(e -> { limparEdicao(); carregarFavoritos(); });
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }
    @Override public void aoAbrir() { carregarCatalogos(); }
    @FXML private void aoAtualizar() { carregarCatalogos(); }

    private void carregarCatalogos() {
        if (ocupado || aplicacao == null) return;
        executar("Carregando usuários e criptomoedas...", () -> new Catalogos(
                aplicacao.getContexto().getUsuarioService().listar(),
                aplicacao.getContexto().getCriptomoedaService().listar()), catalogos -> {
            Usuario atual = seletorUsuario.getValue();
            seletorUsuario.getItems().setAll(catalogos.usuarios());
            seletorCriptomoeda.getItems().setAll(catalogos.criptomoedas());
            if (atual != null) seletorUsuario.getItems().stream().filter(atual::equals).findFirst().ifPresent(seletorUsuario::setValue);
            if (seletorUsuario.getValue() == null) {
                tabelaFavoritos.getItems().clear();
                rotuloResumo.setText(catalogos.usuarios().isEmpty() ? "Cadastre um usuário para começar." : "Selecione um usuário.");
            } else carregarFavoritos();
            if (catalogos.criptomoedas().isEmpty()) status("Não há criptomoedas cadastradas no banco.", "texto-mudo");
            else status("Catálogos carregados do PostgreSQL.", "texto-ok");
        });
    }

    private void carregarFavoritos() {
        Usuario usuario = seletorUsuario.getValue();
        if (ocupado || aplicacao == null || usuario == null) return;
        executar("Carregando favoritos...", () -> aplicacao.getContexto().getFavoritoService().listarPorUsuario(usuario.getId()), itens -> {
            tabelaFavoritos.getItems().setAll(itens);
            rotuloResumo.setText(itens.size() + (itens.size() == 1 ? " favorito" : " favoritos"));
            status("Lista atualizada para " + usuario.getNome() + ".", "texto-ok");
        });
    }

    @FXML private void aoSalvar() {
        if (ocupado) return;
        Usuario usuario = seletorUsuario.getValue();
        Criptomoeda cripto = seletorCriptomoeda.getValue();
        if (usuario == null || cripto == null) {
            status("Selecione um usuário e uma criptomoeda cadastrados.", "texto-erro");
            return;
        }
        if (edicao == null) {
            executar("Inserindo favorito...", () -> aplicacao.getContexto().getFavoritoService().inserir(usuario.getId(), cripto.getId()), criado -> {
                limparEdicao(); status("Favorito " + criado.getId() + " inserido.", "texto-ok"); carregarFavoritos();
            });
        } else {
            executar("Alterando favorito...", () -> aplicacao.getContexto().getFavoritoService().alterar(edicao.getId(), cripto.getId()), alterado -> {
                limparEdicao(); status("Favorito " + alterado.getId() + " atualizado.", "texto-ok"); carregarFavoritos();
            });
        }
    }

    @FXML private void aoCancelar() { limparEdicao(); status("Edição cancelada.", "texto-mudo"); }

    private TableCell<FavoritoComCotacao, Void> criarAcoes() {
        Button editar = new Button("Editar"), remover = new Button("Remover");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        remover.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox botoes = new HBox(7, editar, remover);
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                TableRow<FavoritoComCotacao> linha = getTableRow();
                FavoritoComCotacao registro = vazio || linha == null ? null : linha.getItem();
                if (registro == null) { setGraphic(null); return; }
                editar.setOnAction(e -> iniciarEdicao(registro.favorito()));
                remover.setOnAction(e -> confirmarRemocao(registro.favorito()));
                setGraphic(botoes);
            }
        };
    }

    private void iniciarEdicao(Favorito favorito) {
        if (ocupado) return;
        edicao = favorito;
        seletorCriptomoeda.getItems().stream().filter(favorito.getCriptomoeda()::equals).findFirst().ifPresent(seletorCriptomoeda::setValue);
        seletorUsuario.setDisable(true);
        botaoSalvar.setText("Salvar alterações");
        botaoCancelar.setVisible(true); botaoCancelar.setManaged(true);
    }

    private void confirmarRemocao(Favorito favorito) {
        if (ocupado || !Dialogos.confirmar(janela(), "Remover favorito",
                "Remover " + simbolo(favorito) + " dos favoritos de " + nomeUsuario(favorito) + "?")) return;
        executar("Removendo favorito...", () -> { aplicacao.getContexto().getFavoritoService().remover(favorito.getId()); return favorito.getId(); }, id -> {
            limparEdicao(); status("Favorito removido.", "texto-ok"); carregarFavoritos();
        });
    }

    private void limparEdicao() {
        edicao = null; seletorUsuario.setDisable(false); seletorCriptomoeda.setValue(null);
        botaoSalvar.setText("Inserir favorito"); botaoCancelar.setVisible(false); botaoCancelar.setManaged(false);
    }

    private <T> void executar(String mensagem, Operacao<T> operacao, java.util.function.Consumer<T> sucesso) {
        ocupado = true; definirControles(true); status(mensagem, "texto-mudo");
        Task<T> tarefa = new Task<>() { @Override protected T call() throws Exception { return operacao.executar(); } };
        tarefa.setOnSucceeded(e -> { ocupado = false; definirControles(false); sucesso.accept(tarefa.getValue()); });
        tarefa.setOnFailed(e -> {
            ocupado = false; definirControles(false);
            Throwable erro = tarefa.getException(); status(Dialogos.mensagemDeErro(erro), "texto-erro");
            Dialogos.erro(janela(), "Operação de favoritos", erro);
        });
        Thread thread = new Thread(tarefa, "favoritos-ui"); thread.setDaemon(true); thread.start();
    }

    private void definirControles(boolean desabilitado) {
        botaoAtualizar.setDisable(desabilitado); botaoSalvar.setDisable(desabilitado);
        botaoCancelar.setDisable(desabilitado); seletorUsuario.setDisable(desabilitado || edicao != null);
        seletorCriptomoeda.setDisable(desabilitado); tabelaFavoritos.setDisable(desabilitado);
    }

    private void status(String texto, String classe) {
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto);
    }
    private Window janela() { return tabelaFavoritos.getScene() == null ? null : tabelaFavoritos.getScene().getWindow(); }
    private static String nomeUsuario(Favorito f) { return f.getUsuario() == null ? "—" : f.getUsuario().getNome(); }
    private static String nomeCripto(Favorito f) { return f.getCriptomoeda() == null ? "—" : f.getCriptomoeda().getNome(); }
    private static String simbolo(Favorito f) { return f.getCriptomoeda() == null ? "—" : f.getCriptomoeda().getSimbolo(); }

    private record Catalogos(List<Usuario> usuarios, List<Criptomoeda> criptomoedas) { }
    @FunctionalInterface private interface Operacao<T> { T executar() throws Exception; }
}