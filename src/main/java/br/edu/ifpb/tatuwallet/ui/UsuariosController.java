package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.VinculosUsuario;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/**
 * Tela de gerenciamento de usuários (UC-01 a UC-04).
 *
 * <p>O controller apenas orquestra a interface: todas as validações e regras de negócio
 * permanecem no {@code UsuarioService}, acessado pelo {@link ContextoAplicacao} (injeção
 * manual). A listagem roda em thread separada para não bloquear a interface e a tabela é
 * recarregada do banco após cada operação, garantindo que a tela mostre apenas dados
 * persistidos no PostgreSQL.</p>
 */
public class UsuariosController implements TelaController {

    @FXML
    private TableView<Usuario> tabelaUsuarios;
    @FXML
    private TableColumn<Usuario, Long> colunaId;
    @FXML
    private TableColumn<Usuario, String> colunaNome;
    @FXML
    private TableColumn<Usuario, String> colunaEmail;
    @FXML
    private TableColumn<Usuario, Void> colunaAcoes;
    @FXML
    private Label rotuloResumo;
    @FXML
    private Label rotuloStatus;
    @FXML
    private Button botaoNovo;

    private AplicacaoController aplicacao;
    private boolean carregando;

    @FXML
    public void initialize() {
        colunaId.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getId()));
        colunaNome.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getNome()));
        colunaEmail.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getEmail()));
        colunaAcoes.setCellFactory(coluna -> criarCelulaAcoes());
        tabelaUsuarios.getSortOrder().add(colunaId);
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
    }

    @Override
    public void aoAbrir() {
        carregarUsuarios();
    }

    /* ------------------------------------------------------------------
       Listagem (UC-02)
       ------------------------------------------------------------------ */

    private void carregarUsuarios() {
        if (carregando || aplicacao == null) {
            return;
        }
        carregando = true;
        botaoNovo.setDisable(true);
        rotuloResumo.setText("Carregando usuários do PostgreSQL...");

        Task<List<Usuario>> tarefa = new Task<>() {
            @Override
            protected List<Usuario> call() {
                return aplicacao.getContexto().getUsuarioService().listar();
            }
        };

        tarefa.setOnSucceeded(evento -> {
            carregando = false;
            botaoNovo.setDisable(false);
            preencherTabela(tarefa.getValue());
        });
        tarefa.setOnFailed(evento -> {
            carregando = false;
            botaoNovo.setDisable(false);
            rotuloResumo.setText("Não foi possível carregar os usuários.");
            definirStatus(Dialogos.mensagemDeErro(tarefa.getException()), "texto-erro");
        });

        Thread thread = new Thread(tarefa, "usuarios-listagem");
        thread.setDaemon(true);
        thread.start();
    }

    private void preencherTabela(List<Usuario> usuarios) {
        List<Usuario> seguros = usuarios == null ? List.of() : usuarios;
        tabelaUsuarios.getItems().setAll(seguros);
        rotuloResumo.setText(seguros.isEmpty()
                ? "Nenhum usuário cadastrado."
                : seguros.size() + (seguros.size() == 1 ? " usuário cadastrado." : " usuários cadastrados."));
    }

    /* ------------------------------------------------------------------
       Cadastro e edição (UC-01 e UC-03)
       ------------------------------------------------------------------ */

    @FXML
    private void aoCadastrar() {
        abrirDialogo(null);
    }

    private void abrirDialogo(Usuario existente) {
        if (carregando || aplicacao == null) {
            return;
        }
        Optional<Usuario> resultado = new UsuarioDialog(existente).showAndWait();
        resultado.ifPresent(this::salvar);
    }

    private void salvar(Usuario dados) {
        try {
            if (dados.getId() == null) {
                aplicacao.getContexto().getUsuarioService()
                        .inserir(dados.getNome(), dados.getEmail());
                informarSucesso("Usuário \"" + dados.getNome() + "\" cadastrado com sucesso.");
            } else {
                aplicacao.getContexto().getUsuarioService()
                        .alterar(dados.getId(), dados.getNome(), dados.getEmail());
                informarSucesso("Usuário \"" + dados.getNome() + "\" atualizado com sucesso.");
            }
        } catch (Exception e) {
            Dialogos.erro(janela(), "Falha ao salvar usuário", e);
            definirStatus(Dialogos.mensagemDeErro(e), "texto-erro");
        }
        carregarUsuarios();
    }

    /* ------------------------------------------------------------------
       Remoção (UC-04)
       ------------------------------------------------------------------ */

    private void confirmarExclusao(Usuario usuario) {
        if (carregando || aplicacao == null) {
            return;
        }
        try {
            VinculosUsuario vinculos = aplicacao.getContexto().getUsuarioService()
                    .vinculos(usuario.getId());
            String aviso = montarAvisoExclusao(usuario, vinculos);
            if (!Dialogos.confirmar(janela(), "Remover usuário", aviso)) {
                return;
            }
            aplicacao.getContexto().getUsuarioService().remover(usuario.getId());
            informarSucesso("Usuário \"" + usuario.getNome() + "\" removido com sucesso.");
        } catch (Exception e) {
            Dialogos.erro(janela(), "Falha ao remover usuário", e);
            definirStatus(Dialogos.mensagemDeErro(e), "texto-erro");
        }
        carregarUsuarios();
    }

    private String montarAvisoExclusao(Usuario usuario, VinculosUsuario vinculos) {
        return "O usuário \"" + usuario.getNome() + "\" (" + usuario.getEmail() + ") será removido.\n\n"
                + "O sistema usa exclusão em cascata: as carteiras, os favoritos e as movimentações "
                + "fiat vinculados a este usuário também poderão ser removidos.\n\n"
                + "Vínculos atuais: " + vinculos.carteiras() + " carteira(s), "
                + vinculos.favoritos() + " favorito(s), " + vinculos.movimentacoes()
                + " movimentação(ões) fiat.\n\nDeseja realmente remover?";
    }

    /* ------------------------------------------------------------------
       Suporte
       ------------------------------------------------------------------ */

    private TableCell<Usuario, Void> criarCelulaAcoes() {
        Button editar = new Button("Editar");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        Button excluir = new Button("Excluir");
        excluir.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox acoes = new HBox(8.0, editar, excluir);

        TableCell<Usuario, Void> celula = new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                TableRow<Usuario> linha = getTableRow();
                Usuario usuario = (vazio || linha == null) ? null : linha.getItem();
                if (usuario == null) {
                    setGraphic(null);
                } else {
                    editar.setOnAction(evento -> abrirDialogo(usuario));
                    excluir.setOnAction(evento -> confirmarExclusao(usuario));
                    setGraphic(acoes);
                }
            }
        };
        return celula;
    }

    private void informarSucesso(String mensagem) {
        definirStatus(mensagem, "texto-ok");
    }

    private void definirStatus(String mensagem, String classe) {
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe);
        rotuloStatus.setText(mensagem);
    }

    private Window janela() {
        return tabelaUsuarios.getScene() == null ? null : tabelaUsuarios.getScene().getWindow();
    }
}
