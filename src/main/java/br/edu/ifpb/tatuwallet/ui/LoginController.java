package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Usuario;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.util.List;

/** Acesso local por seleção de conta existente ou cadastro de usuário. */
public class LoginController {
    @FXML private ComboBox<Usuario> seletorUsuario;
    @FXML private TextField campoNome, campoEmail;
    @FXML private Button botaoEntrar, botaoCriar;
    @FXML private Label rotuloStatus;
    private AplicacaoController aplicacao;
    private boolean carregando;

    @FXML public void initialize() {
        seletorUsuario.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Usuario u) { return u == null ? "" : u.getNome() + " · " + u.getEmail(); }
            @Override public Usuario fromString(String texto) { return null; }
        });
        carregarUsuarios();
    }

    public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; carregarUsuarios(); }

    public void setContexto(ContextoAplicacao contexto) {
        // O contexto compartilhado é fornecido pelo controller principal.
    }

    @FXML private void aoEntrar() {
        Usuario usuario = seletorUsuario.getValue();
        if (usuario == null) { status("Selecione uma conta para continuar.", "texto-erro"); return; }
        aplicacao.entrarComo(usuario);
    }

    @FXML private void aoCriarConta() {
        String nome = campoNome.getText() == null ? "" : campoNome.getText().trim();
        String email = campoEmail.getText() == null ? "" : campoEmail.getText().trim();
        if (nome.isBlank() || email.isBlank()) { status("Informe seu nome e e-mail.", "texto-erro"); return; }
        executar(() -> aplicacao.getContexto().getUsuarioService().inserir(nome, email), usuario -> {
            campoNome.clear(); campoEmail.clear(); aplicacao.entrarComo(usuario);
        });
    }

    private void carregarUsuarios() {
        if (aplicacao == null || carregando) return;
        carregando = true;
        executar(() -> aplicacao.getContexto().getUsuarioService().listar(), usuarios -> {
            carregando = false;
            seletorUsuario.getItems().setAll(usuarios);
            if (usuarios.isEmpty()) status("Ainda não há contas. Crie uma para começar.", "texto-mudo");
            else status("Selecione sua conta ou crie uma nova.", "texto-mudo");
        });
    }

    private <T> void executar(Operacao<T> operacao, java.util.function.Consumer<T> sucesso) {
        bloquear(true);
        Task<T> tarefa = new Task<>() { @Override protected T call() throws Exception { return operacao.executar(); } };
        tarefa.setOnSucceeded(e -> { bloquear(false); sucesso.accept(tarefa.getValue()); });
        tarefa.setOnFailed(e -> {
            carregando = false; bloquear(false); Throwable erro = tarefa.getException();
            status(Dialogos.mensagemDeErro(erro), "texto-erro");
            Dialogos.erro(null, "Acesso ao Tatu Wallet", erro);
        });
        Thread thread = new Thread(tarefa, "acesso-usuarios"); thread.setDaemon(true); thread.start();
    }

    private void bloquear(boolean valor) { seletorUsuario.setDisable(valor); botaoEntrar.setDisable(valor); botaoCriar.setDisable(valor); }
    private void status(String texto, String classe) {
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe); rotuloStatus.setText(texto);
    }
    @FunctionalInterface private interface Operacao<T> { T executar() throws Exception; }
}