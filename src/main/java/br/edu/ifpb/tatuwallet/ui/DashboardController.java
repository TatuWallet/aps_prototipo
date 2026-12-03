package br.edu.ifpb.tatuwallet.ui;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Controller do Dashboard.
 *
 * <p>Exibe apenas informações reais: os totais são lidos dos services existentes
 * ({@code UsuarioService}, {@code CarteiraService}, {@code CriptomoedaService},
 * {@code CotacaoService}) em uma thread de trabalho, sem bloquear a interface.
 * Nenhum saldo, cotação ou movimentação é inventado. Se o banco estiver indisponível,
 * os valores ficam com "—" e a tela informa o motivo.</p>
 */
public class DashboardController implements TelaController {

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final String SEM_DADO = "—";

    @FXML
    private Label valorUsuarios;
    @FXML
    private Label valorCarteiras;
    @FXML
    private Label valorCriptomoedas;
    @FXML
    private Label valorCotacoes;
    @FXML
    private Label avisoResumo;

    @FXML
    private Button atalhoUsuarios;
    @FXML
    private Button atalhoCarteiras;
    @FXML
    private Button atalhoSaldos;
    @FXML
    private Button atalhoTransacoes;
    @FXML
    private Button atalhoCotacoes;
    @FXML
    private Button atalhoMovimentacoes;
    @FXML
    private Button atalhoFavoritos;

    private AplicacaoController aplicacao;
    private boolean carregando;

    @FXML
    public void initialize() {
        atalhoUsuarios.setOnAction(evento -> navegar(Pagina.USUARIOS));
        atalhoCarteiras.setOnAction(evento -> navegar(Pagina.CARTEIRAS));
        atalhoSaldos.setOnAction(evento -> navegar(Pagina.SALDOS));
        atalhoTransacoes.setOnAction(evento -> navegar(Pagina.TRANSACOES));
        atalhoCotacoes.setOnAction(evento -> navegar(Pagina.COTACOES));
        atalhoMovimentacoes.setOnAction(evento -> navegar(Pagina.MOVIMENTACOES_FIAT));
        atalhoFavoritos.setOnAction(evento -> navegar(Pagina.FAVORITOS));
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
    }

    @Override
    public void aoAbrir() {
        carregarResumo();
    }

    private void navegar(Pagina pagina) {
        if (aplicacao != null) {
            aplicacao.navegar(pagina);
        }
    }

    private void carregarResumo() {
        if (carregando || aplicacao == null) {
            return;
        }
        carregando = true;

        aplicarValores(null);
        avisoResumo.getStyleClass().removeAll("texto-erro", "texto-mudo");
        avisoResumo.getStyleClass().add("texto-mudo");
        avisoResumo.setText("Carregando dados do PostgreSQL...");

        Task<Resumo> tarefa = new Task<>() {
            @Override
            protected Resumo call() {
                return lerResumo();
            }
        };

        tarefa.setOnSucceeded(evento -> {
            carregando = false;
            Resumo resumo = tarefa.getValue();
            aplicarValores(resumo);
            if (resumo.falhou()) {
                avisoResumo.getStyleClass().removeAll("texto-erro", "texto-mudo");
                avisoResumo.getStyleClass().add("texto-erro");
                avisoResumo.setText(resumo.mensagem());
            } else {
                avisoResumo.getStyleClass().removeAll("texto-erro", "texto-mudo");
                avisoResumo.getStyleClass().add("texto-mudo");
                avisoResumo.setText("Dados lidos do PostgreSQL às " + LocalTime.now().format(FORMATO_HORA) + ".");
            }
        });

        tarefa.setOnFailed(evento -> {
            carregando = false;
            aplicarValores(null);
            avisoResumo.getStyleClass().removeAll("texto-erro", "texto-mudo");
            avisoResumo.getStyleClass().add("texto-erro");
            avisoResumo.setText("Não foi possível consultar o banco de dados.");
        });

        Thread thread = new Thread(tarefa, "dashboard-resumo");
        thread.setDaemon(true);
        thread.start();
    }

    private Resumo lerResumo() {
        try {
            ContextoAplicacao contexto = aplicacao.getContexto();
            int usuarios = contexto.getUsuarioService().listar().size();
            Long usuarioId = contexto.getUsuarioAtivo().getId();
            int carteiras = contexto.getCarteiraService().listarPorUsuario(usuarioId).size();
            int criptomoedas = contexto.getCriptomoedaService().listar().size();
            int cotacoes = contexto.getCotacaoService().listarHistorico(null, null, null).size();
            return new Resumo(String.valueOf(usuarios), String.valueOf(carteiras),
                    String.valueOf(criptomoedas), String.valueOf(cotacoes),
                    false, null);
        } catch (RuntimeException e) {
            return new Resumo(SEM_DADO, SEM_DADO, SEM_DADO, SEM_DADO,
                    true, "PostgreSQL indisponível: não foi possível carregar os totais. "
                    + "Verifique o container 'tatu-pg' e o schema aplicado.");
        }
    }

    private void aplicarValores(Resumo resumo) {
        valorUsuarios.setText(resumo == null ? SEM_DADO : resumo.usuarios());
        valorCarteiras.setText(resumo == null ? SEM_DADO : resumo.carteiras());
        valorCriptomoedas.setText(resumo == null ? SEM_DADO : resumo.criptomoedas());
        valorCotacoes.setText(resumo == null ? SEM_DADO : resumo.cotacoes());
    }

    /** Totais reais lidos dos services, ou indicativo de falha com mensagem em português. */
    private record Resumo(String usuarios, String carteiras, String criptomoedas, String cotacoes,
                          boolean falhou, String mensagem) {
    }
}
