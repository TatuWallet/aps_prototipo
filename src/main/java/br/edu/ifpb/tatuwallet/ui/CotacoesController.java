package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/** Gerencia cotações históricas exclusivamente pelos Services existentes (UC-17 a UC-20). */
public class CotacoesController implements TelaController {

    @FXML private TableView<PrecoHistorico> tabelaCotacoes;
    @FXML private TableColumn<PrecoHistorico, Long> colunaId;
    @FXML private TableColumn<PrecoHistorico, String> colunaCriptomoeda;
    @FXML private TableColumn<PrecoHistorico, String> colunaPreco;
    @FXML private TableColumn<PrecoHistorico, String> colunaDataHora;
    @FXML private TableColumn<PrecoHistorico, Void> colunaAcoes;
    @FXML private ComboBox<Criptomoeda> filtroCriptomoeda;
    @FXML private DatePicker filtroDe;
    @FXML private DatePicker filtroAte;
    @FXML private Label rotuloResumo;
    @FXML private Label rotuloStatus;
    @FXML private Button botaoNova;
    @FXML private Button botaoFiltrar;

    private AplicacaoController aplicacao;
    private List<Criptomoeda> criptomoedas = List.of();
    private boolean carregando;
    private boolean salvando;
    private Long moedaInicialId;

    void prepararMoeda(Long id) {
        moedaInicialId = id;
    }

    @FXML
    public void initialize() {
        colunaId.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        colunaCriptomoeda.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().getCriptomoeda() == null ? "-" : c.getValue().getCriptomoeda().getSimbolo()));
        colunaPreco.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().getPreco() == null ? "-" : c.getValue().getPreco().toPlainString()));
        colunaDataHora.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                UiUtils.formatarDataHora(c.getValue().getDataHora())));
        colunaAcoes.setCellFactory(coluna -> criarCelulaAcoes());
        configurarConversor(filtroCriptomoeda);
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) { this.aplicacao = aplicacao; }

    @Override
    public void aoAbrir() {
        if (aplicacao == null || ocupado()) return;
        carregando = true;
        definirStatus("Carregando cotações do PostgreSQL...", "texto-mudo");
        Task<ResultadoInicial> tarefa = new Task<>() {
            @Override protected ResultadoInicial call() {
                return new ResultadoInicial(aplicacao.getContexto().getCriptomoedaService().listar(),
                        aplicacao.getContexto().getCotacaoService().listarHistorico(moedaInicialId, null, null));
            }
        };
        tarefa.setOnSucceeded(e -> {
            carregando = false;
            criptomoedas = tarefa.getValue().criptomoedas();
            filtroCriptomoeda.getItems().setAll(criptomoedas);
            criptomoedas.stream().filter(moeda -> Objects.equals(moeda.getId(), moedaInicialId))
                    .findFirst().ifPresent(filtroCriptomoeda::setValue);
            preencherTabela(tarefa.getValue().cotacoes());
            definirStatus("Dados atualizados.", "texto-ok");
            finalizarTarefa();
        });
        tarefa.setOnFailed(e -> {
            falhaCarregamento(tarefa.getException());
            finalizarTarefa();
        });
        iniciar(tarefa, "cotacoes-carregamento");
    }

    @FXML private void aoFiltrar() { carregarFiltradas(); }
    @FXML private void aoLimparFiltros() {
        filtroCriptomoeda.setValue(null);
        filtroDe.setValue(null);
        filtroAte.setValue(null);
        carregarFiltradas();
    }
    @FXML private void aoCadastrar() { abrirFormulario(null); }

    private void carregarFiltradas() {
        if (ocupado() || aplicacao == null) return;
        LocalDateTime de = filtroDe.getValue() == null ? null : filtroDe.getValue().atStartOfDay();
        LocalDateTime ate = filtroAte.getValue() == null ? null : filtroAte.getValue().atTime(LocalTime.MAX);
        Criptomoeda selecionada = filtroCriptomoeda.getValue();
        Long criptomoedaId = selecionada == null ? null : selecionada.getId();
        if (de != null && ate != null && de.isAfter(ate)) {
            definirStatus("A data inicial deve ser anterior à data final.", "texto-erro");
            return;
        }
        carregando = true;
        Task<List<PrecoHistorico>> tarefa = new Task<>() {
            @Override protected List<PrecoHistorico> call() {
                return aplicacao.getContexto().getCotacaoService().listarHistorico(
                        criptomoedaId, de, ate);
            }
        };
        tarefa.setOnSucceeded(e -> {
            carregando = false;
            preencherTabela(tarefa.getValue());
            definirStatus("Filtro aplicado.", "texto-ok");
            finalizarTarefa();
        });
        tarefa.setOnFailed(e -> {
            falhaCarregamento(tarefa.getException());
            finalizarTarefa();
        });
        iniciar(tarefa, "cotacoes-filtro");
    }

    private void abrirFormulario(PrecoHistorico existente) {
        if (carregando || criptomoedas.isEmpty()) {
            if (criptomoedas.isEmpty()) definirStatus("Cadastre uma criptomoeda antes de inserir cotações.", "texto-erro");
            return;
        }
        try {
            new CotacaoDialog(janela(), criptomoedas, existente).showAndWait()
                    .ifPresent(dados -> salvar(dados, existente != null));
        } catch (IllegalArgumentException erro) {
            Dialogos.erro(janela(), "Dados inválidos", erro);
        }
    }

    private void salvar(PrecoHistorico dados, boolean edicao) {
        if (ocupado() || aplicacao == null) return;
        salvando = true;
        atualizarControles(true);
        definirStatus(edicao ? "Atualizando cotação..." : "Cadastrando cotação...", "texto-mudo");
        Task<PrecoHistorico> tarefa = new Task<>() {
            @Override protected PrecoHistorico call() {
                if (edicao) {
                    return aplicacao.getContexto().getCotacaoService()
                            .alterar(dados.getId(), dados.getPreco(), dados.getDataHora());
                }
                return aplicacao.getContexto().getCotacaoService().inserir(
                        dados.getCriptomoeda().getId(), dados.getPreco(), dados.getDataHora());
            }
        };
        tarefa.setOnSucceeded(e -> {
            salvando = false;
            atualizarControles(false);
            PrecoHistorico resultado = tarefa.getValue();
            definirStatus(edicao ? "Cotação atualizada com sucesso."
                    : "Cotação " + resultado.getId() + " cadastrada com sucesso.", "texto-ok");
            carregarFiltradas();
        });
        tarefa.setOnFailed(e -> falhaEscrita("Falha ao salvar cotação", tarefa.getException()));
        iniciar(tarefa, "cotacoes-salvar");
    }

    private void excluir(PrecoHistorico cotacao) {
        if (ocupado()) return;
        String simbolo = cotacao.getCriptomoeda() == null ? "-" : cotacao.getCriptomoeda().getSimbolo();
        if (!Dialogos.confirmar(janela(), "Remover cotação", "Remover a cotação " + cotacao.getId()
                + " de " + simbolo + " no valor de " + cotacao.getPreco() + "?")) return;
        salvando = true;
        atualizarControles(true);
        definirStatus("Removendo cotação...", "texto-mudo");
        Task<Void> tarefa = new Task<>() {
            @Override protected Void call() {
                aplicacao.getContexto().getCotacaoService().remover(cotacao.getId());
                return null;
            }
        };
        tarefa.setOnSucceeded(e -> {
            salvando = false;
            atualizarControles(false);
            definirStatus("Cotação removida com sucesso.", "texto-ok");
            carregarFiltradas();
        });
        tarefa.setOnFailed(e -> falhaEscrita("Falha ao remover cotação", tarefa.getException()));
        iniciar(tarefa, "cotacoes-remover");
    }

    private TableCell<PrecoHistorico, Void> criarCelulaAcoes() {
        Button editar = new Button("Editar");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        Button remover = new Button("Remover");
        remover.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox botoes = new HBox(7, editar, remover);
        return new TableCell<>() {
            @Override protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                TableRow<PrecoHistorico> linha = getTableRow();
                PrecoHistorico cotacao = vazio || linha == null ? null : linha.getItem();
                if (cotacao == null) setGraphic(null);
                else {
                    editar.setOnAction(e -> abrirFormulario(cotacao));
                    remover.setOnAction(e -> excluir(cotacao));
                    setGraphic(botoes);
                }
            }
        };
    }

    private void preencherTabela(List<PrecoHistorico> cotacoes) {
        List<PrecoHistorico> seguras = cotacoes == null ? List.of() : cotacoes;
        tabelaCotacoes.getItems().setAll(seguras);
        rotuloResumo.setText(seguras.isEmpty() ? "Nenhuma cotação encontrada."
                : seguras.size() + (seguras.size() == 1 ? " cotação encontrada." : " cotações encontradas."));
    }

    private void configurarConversor(ComboBox<Criptomoeda> combo) {
        combo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Criptomoeda item) { return item == null ? "Todas" : item.getSimbolo(); }
            @Override public Criptomoeda fromString(String texto) { return null; }
        });
    }

    private void falhaCarregamento(Throwable erro) {
        carregando = false;
        definirStatus(Dialogos.mensagemDeErro(erro), "texto-erro");
        Dialogos.erro(janela(), "Falha ao carregar cotações", erro);
    }

    private void iniciar(Task<?> tarefa, String nome) {
        atualizarControles(true);
        Thread thread = new Thread(tarefa, nome);
        thread.setDaemon(true);
        thread.start();
    }

    private void finalizarTarefa() {
        atualizarControles(false);
    }

    private boolean ocupado() { return carregando || salvando; }

    private void atualizarControles(boolean desabilitado) {
        botaoNova.setDisable(desabilitado);
        botaoFiltrar.setDisable(desabilitado);
        tabelaCotacoes.setDisable(desabilitado);
        filtroCriptomoeda.setDisable(desabilitado);
        filtroDe.setDisable(desabilitado);
        filtroAte.setDisable(desabilitado);
    }

    private void falhaEscrita(String titulo, Throwable erro) {
        salvando = false;
        atualizarControles(false);
        Dialogos.erro(janela(), titulo, erro);
        definirStatus(Dialogos.mensagemDeErro(erro), "texto-erro");
    }

    private void definirStatus(String texto, String classe) {
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe);
        rotuloStatus.setText(texto);
    }

    private Window janela() { return tabelaCotacoes.getScene() == null ? null : tabelaCotacoes.getScene().getWindow(); }

    private record ResultadoInicial(List<Criptomoeda> criptomoedas, List<PrecoHistorico> cotacoes) { }
}
