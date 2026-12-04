package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.blockchain.ConversorUnidades;
import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.BlockchainException;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.RpcException;
import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Transacao;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.logging.Logger;

public class TransacoesController implements TelaController {
    private static final Logger LOGGER = Logger.getLogger(TransacoesController.class.getName());
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final String TODOS_STATUS = "Todos os status";
    private static final String INDISPONIVEL = "Não disponível";
    private static final Comparator<Transacao> MAIS_RECENTES = Comparator
            .comparing(Transacao::getDataHora, Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
            .thenComparing(Transacao::getId, Comparator.nullsLast(Comparator.reverseOrder()));

    private record FiltroCarteira(Carteira carteira) {
        @Override public String toString() {
            return carteira == null ? "Todas as carteiras" : rotuloCarteira(carteira);
        }
    }

    @FXML private ScrollPane pagina;
    @FXML private GridPane campos;
    @FXML private VBox grupoOrigem;
    @FXML private VBox grupoDestino;
    @FXML private VBox grupoValor;
    @FXML private Label aviso;
    @FXML private ComboBox<Carteira> seletorOrigem;
    @FXML private ComboBox<FiltroCarteira> filtroCarteira;
    @FXML private ComboBox<String> filtroStatus;
    @FXML private TextField campoDestino;
    @FXML private TextField campoValor;
    @FXML private Button botaoEnviar;
    private TextField campoInvalido;
    @FXML private Button botaoAtualizarPendentes;
    @FXML private Button botaoRecarregar;
    @FXML private Button botaoCopiarHash;
    @FXML private Button botaoDetalhes;
    @FXML private Label rotuloSaldo;
    @FXML private Label retornoEnvio;
    @FXML private Label retornoHistorico;
    @FXML private Label historicoVazio;
    @FXML private TableView<Transacao> tabelaTransacoes;
    @FXML private TableColumn<Transacao, String> colunaHash;
    @FXML private TableColumn<Transacao, String> colunaValor;
    @FXML private TableColumn<Transacao, String> colunaDataHora;
    @FXML private TableColumn<Transacao, StatusTransacao> colunaStatus;
    @FXML private TableColumn<Transacao, Transacao.Papel> colunaPapel;

    private AplicacaoController aplicacao;
    private ContextoAplicacao contexto;
    private Usuario perfil;
    private List<Carteira> carteiras = List.of();
    private List<Carteira> escopoHistorico = List.of();
    private List<Transacao> historico = List.of();
    private Task<BigDecimal> consultaSaldo;
    private boolean carregandoHistorico;
    private boolean carteirasDisponiveis;
    private boolean enviando;

    @FXML private void initialize() {
        seletorOrigem.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Carteira carteira) {
                return carteira == null ? "" : rotuloCarteira(carteira);
            }

            @Override public Carteira fromString(String texto) {
                throw new UnsupportedOperationException("O seletor usa apenas as carteiras carregadas.");
            }
        });
        seletorOrigem.valueProperty().addListener((obs, antes, depois) -> {
            atualizarAcoes();
            consultarSaldo();
        });
        filtroStatus.getItems().add(TODOS_STATUS);
        Arrays.stream(StatusTransacao.values()).map(Enum::name).forEach(filtroStatus.getItems()::add);
        filtroStatus.setValue(TODOS_STATUS);
        filtroStatus.setOnAction(e -> aplicarStatus());
        botaoEnviar.setGraphic(Icone.TRANSACOES.criar());
        botaoAtualizarPendentes.setGraphic(Icone.ATUALIZAR.criar());
        botaoCopiarHash.setGraphic(Icone.COPIAR.criar());
        aviso.setGraphic(Icone.ATENCAO.criar());
        retornoEnvio.managedProperty().bind(retornoEnvio.textProperty().isNotEmpty());
        retornoEnvio.visibleProperty().bind(retornoEnvio.managedProperty());
        campoDestino.textProperty().addListener((obs, antes, depois) -> limparValidacao(campoDestino));
        campoValor.textProperty().addListener((obs, antes, depois) -> limparValidacao(campoValor));
        retornoHistorico.managedProperty().bind(retornoHistorico.textProperty().isNotEmpty());
        retornoHistorico.visibleProperty().bind(retornoHistorico.managedProperty());

        configurarTabela();
        tabelaTransacoes.prefHeightProperty().bind(javafx.beans.binding.Bindings.when(
                javafx.beans.binding.Bindings.isEmpty(tabelaTransacoes.getItems())).then(112).otherwise(310));
        reorganizar(false);
        pagina.viewportBoundsProperty().addListener((obs, antes, depois) -> {
            if ((antes.getWidth() >= 860) != (depois.getWidth() >= 860)) {
                reorganizar(depois.getWidth() >= 860);
            }
        });
        pagina.sceneProperty().addListener((obs, antes, depois) -> {
            if (depois == null && consultaSaldo != null) consultaSaldo.cancel();
        });
        rotuloSaldo.setText("Carregando carteiras do perfil…");
        atualizarAcoes();
    }

    private void reorganizar(boolean horizontal) {
        var primeira = new ColumnConstraints();
        primeira.setPercentWidth(horizontal ? 31 : 100);
        var destino = new ColumnConstraints();
        destino.setPercentWidth(44);
        var valor = new ColumnConstraints();
        valor.setPercentWidth(25);
        campos.getColumnConstraints().setAll(horizontal ? List.of(primeira, destino, valor) : List.of(primeira));
        GridPane.setConstraints(grupoDestino, horizontal ? 1 : 0, horizontal ? 0 : 1);
        GridPane.setConstraints(grupoValor, horizontal ? 2 : 0, horizontal ? 0 : 2);
        GridPane.setConstraints(aviso, 0, horizontal ? 1 : 3, horizontal ? 2 : 1, 1);
        GridPane.setConstraints(botaoEnviar, horizontal ? 2 : 0, horizontal ? 1 : 4);
    }

    private void configurarTabela() {
        colunaHash.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getHash()));
        colunaHash.setCellFactory(c -> new TableCell<>() {
            private final Button copiar = Icone.COPIAR.botao("Copiar hash completo");
            private final Label hash = new Label();
            private final HBox conteudo = new HBox(5, hash, copiar);
            {
                conteudo.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                hash.getStyleClass().add("hash-celula");
                copiar.setOnAction(e -> copiarNaPagina(getItem()));
            }

            @Override protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                hash.setText(abreviar(item));
                copiar.setVisible(presente(item));
                copiar.setManaged(presente(item));
                setGraphic(vazio ? null : conteudo);
            }
        });
        colunaPapel.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().identificarPapel(escopoHistorico)));
        colunaStatus.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStatus()));
        colunaValor.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(formatarEth(c.getValue().getValorEth())));
        colunaDataHora.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(formatarData(c.getValue())));
        Indicadores.usarEm(colunaStatus);
        Indicadores.usarEm(colunaPapel);
        tabelaTransacoes.getSelectionModel().selectedItemProperty().addListener((obs, antes, depois) -> atualizarAcoes());
        tabelaTransacoes.setRowFactory(tabela -> {
            TableRow<Transacao> linha = new TableRow<>();
            linha.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !linha.isEmpty() && !carregandoHistorico) aoDetalhes();
            });
            return linha;
        });
        tabelaTransacoes.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && e.getTarget() == tabelaTransacoes) {
                e.consume();
                if (!botaoDetalhes.isDisable()) aoDetalhes();
            }
        });
        tabelaTransacoes.widthProperty().addListener((obs, antes, depois) -> {
            var politica = depois.doubleValue() >= 670
                    ? TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN : TableView.UNCONSTRAINED_RESIZE_POLICY;
            if (tabelaTransacoes.getColumnResizePolicy() != politica) tabelaTransacoes.setColumnResizePolicy(politica);
        });
    }

    @Override public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
        contexto = aplicacao.getContexto();
    }

    @Override public void aoAbrir() {
        perfil = contexto.getUsuarioAtivo();
        carregarCarteiras();
    }

    @FXML private void aoRecarregar() {
        carregarCarteiras();
    }

    private void carregarCarteiras() {
        if (carregandoHistorico) return;
        historicoOcupado("Carregando carteiras e histórico…");
        var origemAnterior = seletorOrigem.getValue();
        var filtroAnterior = filtroCarteira.getValue();
        Long idPerfil = perfil.getId();
        executar(() -> contexto.getCarteiraService().listarPorUsuario(idPerfil), lista -> {
            if (!ativa()) return;
            carteiras = lista;
            carteirasDisponiveis = true;
            filtroCarteira.setOnAction(null);
            seletorOrigem.getItems().setAll(lista.stream().filter(c -> c.getTipo() == TipoCarteira.CRIADA).toList());
            var origens = seletorOrigem.getItems();
            seletorOrigem.setValue(origens.stream().filter(c -> mesmaCarteira(c, origemAnterior))
                    .findFirst().orElse(origens.isEmpty() ? null : origens.get(0)));
            var filtros = filtroCarteira.getItems();
            filtros.setAll(new FiltroCarteira(null));
            lista.stream().map(FiltroCarteira::new).forEach(filtros::add);
            filtroCarteira.setValue(filtros.stream()
                    .filter(f -> filtroAnterior != null && mesmaCarteira(f.carteira(), filtroAnterior.carteira()))
                    .findFirst().orElse(filtros.get(0)));
            filtroCarteira.setOnAction(e -> carregarHistorico());
            consultarSaldo();
            carregarHistorico();
        }, erro -> {
            if (!ativa()) return;
            if (!carteirasDisponiveis) rotuloSaldo.setText("Não foi possível carregar as carteiras do perfil.");
            falhaHistorico(erro);
        });
    }

    private void carregarHistorico() {
        Carteira filtro = filtroCarteira.getValue().carteira();
        List<Carteira> consulta = filtro == null ? carteiras : List.of(filtro);
        historicoOcupado("Carregando histórico…");
        executar(() -> consulta.stream()
                .flatMap(c -> contexto.getTransacaoService().listarHistorico(c.getId()).stream())
                .distinct().sorted(MAIS_RECENTES).toList(), lista -> {
            if (!ativa()) return;
            escopoHistorico = consulta;
            historico = lista;
            carregandoHistorico = false;
            retornoHistorico.setText("");
            aplicarStatus();
            tabelaTransacoes.refresh();
            atualizarAcoes();
        }, erro -> {
            if (!ativa()) return;
            boolean mesmoEscopo = consulta.equals(escopoHistorico);
            if (!mesmoEscopo) {
                historico = List.of();
                tabelaTransacoes.getItems().clear();
            }
            falhaHistorico(erro);
        });
    }

    private void aplicarStatus() {
        String status = filtroStatus.getValue();
        tabelaTransacoes.getItems().setAll(historico.stream()
                .filter(t -> TODOS_STATUS.equals(status) || status.equals(t.getStatus().name()))
                .toList());
        if (!carregandoHistorico && retornoHistorico.getText().isEmpty()) {
            historicoVazio.setText("Nenhuma transação para os filtros selecionados.");
        }
    }

    private void historicoOcupado(String texto) {
        carregandoHistorico = true;
        retornoHistorico.setText(texto);
        historicoVazio.setText(texto);
        atualizarAcoes();
    }

    private void falhaHistorico(Throwable erro) {
        registrar("Falha ao carregar histórico", erro);
        carregandoHistorico = false;
        String texto = erro instanceof PersistenciaException
                ? "Não foi possível consultar o histórico no PostgreSQL."
                : "Não foi possível carregar o histórico.";
        retornoHistorico.setText(texto + " Use Recarregar histórico para tentar novamente.");
        historicoVazio.setText(texto);
        atualizarAcoes();
    }

    private void consultarSaldo() {
        if (consultaSaldo != null) consultaSaldo.cancel();
        SaldosUi.indicarValorExato(rotuloSaldo, null);
        Carteira origem = seletorOrigem.getValue();
        if (origem == null) {
            rotuloSaldo.setText(seletorOrigem.getItems().isEmpty()
                    ? "Crie uma carteira no Anvil para habilitar o envio."
                    : "Selecione uma carteira para consultar o saldo.");
            return;
        }
        rotuloSaldo.setText("Consultando saldo no Anvil…");
        consultaSaldo = executar(() -> contexto.getSaldoService().consultarSaldoOnChain(origem.getId()), saldo -> {
            if (!ativa() || seletorOrigem.getValue() != origem) return;
            rotuloSaldo.setText("Saldo disponível: " + SaldosUi.resumir(saldo) + " ETH");
            SaldosUi.indicarValorExato(rotuloSaldo, saldo);
        }, erro -> {
            if (!ativa() || seletorOrigem.getValue() != origem) return;
            registrar("Falha na consulta de saldo", erro);
            rotuloSaldo.setText(erro instanceof AnvilIndisponivelException ? "Anvil indisponível."
                    : erro instanceof PersistenciaException ? "Consulta de saldo indisponível. Verifique o PostgreSQL."
                    : "Não foi possível consultar o saldo.");
        });
    }

    @FXML private void aoEnviar() {
        if (!ativa() || botaoEnviar.isDisable()) return;
        Carteira origem = seletorOrigem.getValue();
        String destino = campoDestino.getText().trim();
        if (!ValidadorEndereco.ehValido(destino)) {
            feedbackEnvio("Informe um endereço Ethereum válido.", "texto-erro");
            campoInvalido = campoDestino;
            campoDestino.requestFocus();
            return;
        }

        BigDecimal valor;
        try {
            valor = interpretarValor(campoValor.getText());
        } catch (IllegalArgumentException erro) {
            feedbackEnvio("Informe um valor positivo em ETH com até 20 dígitos inteiros e 18 casas decimais.", "texto-erro");
            campoInvalido = campoValor;
            campoValor.requestFocus();
            return;
        }

        VBox resumo = new VBox(10, Modal.rotulo(rotuloCarteira(origem), "secao-titulo"),
                dado("Endereço de origem", origem.getEndereco(), true),
                dado("Endereço de destino", destino, true),
                dado("Valor", formatarEth(valor), false),
                Modal.rotulo("A taxa de rede será determinada pelo Anvil.", "texto-mudo"),
                Modal.rotulo("Rede local. O ETH é fictício e a transferência é irreversível.", "modal-mensagem"));
        Modal.confirmarTransferencia(pagina.getScene().getWindow(), resumo,
                resposta -> enviar(origem, destino, valor, resposta));
    }

    private void enviar(Carteira origem, String destino, BigDecimal valor, Modal.Resposta resposta) {
        enviando = true;
        atualizarAcoes();
        feedbackEnvio("Enviando transação…", "texto-mudo");
        executar(() -> contexto.getTransacaoService().enviar(origem.getId(), destino, valor), t -> {
            resposta.concluir();
            if (!ativa()) return;
            enviando = false;
            campoValor.clear();
            campoDestino.clear();
            switch (t.getStatus()) {
                case CONFIRMADA -> resultadoEnvio(Notificacoes.Tipo.SUCESSO, "Transferência confirmada",
                        "O Anvil confirmou a transferência.", "texto-ok");
                case PENDENTE -> resultadoEnvio(Notificacoes.Tipo.INFORMACAO, "Transferência pendente",
                        "O Anvil retornou um hash. Aguarde o recibo ou use Atualizar pendentes.", "texto-mudo");
                case FALHA -> resultadoEnvio(Notificacoes.Tipo.ERRO, "Falha na transferência",
                        "O recibo do Anvil registrou falha na execução.", "texto-erro");
            }
            consultarSaldo();
            carregarHistorico();
        }, erro -> {
            resposta.concluir();
            if (!ativa()) return;
            enviando = false;
            registrar("Falha durante o envio", erro);
            String texto = mensagemEnvio(erro);
            resultadoEnvio(Notificacoes.Tipo.ERRO, "Resultado do envio", texto, "texto-erro");
            consultarSaldo();
            carregarHistorico();
        });
    }

    private static String mensagemEnvio(Throwable erro) {
        if (erro instanceof SaldoInsuficienteException) return "Saldo insuficiente para o valor informado.";
        if (erro instanceof ValidacaoException || erro instanceof RegistroNaoEncontradoException) {
            return "A carteira de origem não está autorizada a enviar pelo Anvil. Confira a seleção.";
        }
        if (erro instanceof RpcException) return "O Anvil rejeitou uma solicitação. Confira saldo, taxa e histórico antes de tentar novamente.";
        if (erro instanceof BlockchainException) {
            return "Falha de comunicação com o Anvil. O envio pode ter ocorrido. Confira o saldo e o histórico antes de tentar novamente.";
        }
        if (erro instanceof PersistenciaException) {
            return "Falha no PostgreSQL. O envio pode ter ocorrido sem registro no histórico. Confira o Anvil antes de tentar novamente.";
        }
        return "Não foi possível verificar o resultado. Confira o saldo e o histórico antes de tentar novamente.";
    }

    @FXML private void aoAtualizarPendentes() {
        if (carregandoHistorico || enviando) return;
        var consulta = carteiras;
        historicoOcupado("Consultando recibos no Anvil…");
        executar(() -> contexto.getTransacaoService().atualizarPendentes(consulta), resultado -> {
            if (!ativa()) return;
            String mensagem = resultado.atualizadas() == 0 ? "Nenhum status foi alterado."
                    : "Registros atualizados: " + resultado.atualizadas() + ".";
            if (resultado.falhas() > 0) {
                mensagem += " Falhas na atualização: " + resultado.falhas() + ".";
                if (resultado.anvilIndisponivel()) mensagem += " Anvil indisponível durante a consulta.";
            }
            notificar(resultado.falhas() > 0 ? Notificacoes.Tipo.ATENCAO : Notificacoes.Tipo.INFORMACAO,
                    "Atualização de pendentes", mensagem);
            carregarHistorico();
        }, erro -> {
            if (!ativa()) return;
            registrar("Falha ao atualizar pendentes", erro);
            notificar(Notificacoes.Tipo.ERRO, "Falha ao atualizar pendentes", "Não foi possível consultar os registros pendentes.");
            carregarHistorico();
        });
    }

    @FXML private void aoCopiarHash() {
        Transacao t = tabelaTransacoes.getSelectionModel().getSelectedItem();
        if (t != null) copiarNaPagina(t.getHash());
    }

    @FXML private void aoDetalhes() {
        Transacao t = tabelaTransacoes.getSelectionModel().getSelectedItem();
        if (t == null || carregandoHistorico || !ativa()) return;
        Transacao.Papel papel = t.identificarPapel(escopoHistorico);
        Carteira origem = t.getCarteiraOrigem();
        Label rotuloOrigem = new Label(INDISPONIVEL);
        Label retornoCopia = Modal.rotulo("", "texto-mudo");
        VBox conteudo = new VBox(10,
                dadoCopiavel("Hash", new Label(t.getHash()), retornoCopia),
                dadoCopiavel("Endereço de origem", rotuloOrigem, retornoCopia),
                dadoCopiavel("Endereço de destino", new Label(t.getEnderecoDestino()), retornoCopia),
                dado("Valor", formatarEth(t.getValorEth()), false),
                dado("Data/Hora", formatarData(t), false),
                new HBox(8, Indicadores.criar(papel), Indicadores.criar(t.getStatus())),
                retornoCopia);
        conteudo.getStyleClass().add("transacoes-detalhes");
        conteudo.getStylesheets().setAll(pagina.getStylesheets());
        if (origem != null && presente(origem.getEndereco())) {
            rotuloOrigem.setText(origem.getEndereco());
        } else if (origem != null && origem.getId() != null) {
            rotuloOrigem.setText("Consultando endereço…");
            executar(() -> contexto.getCarteiraService().buscarPorId(origem.getId()).getEndereco(),
                    endereco -> rotuloOrigem.setText(presente(endereco) ? endereco : INDISPONIVEL),
                    erro -> {
                        registrar("Falha ao consultar endereço do registro", erro);
                        rotuloOrigem.setText(INDISPONIVEL);
                    });
        }

        Button excluir = new Button("Excluir registro local");
        excluir.getStyleClass().add("btn-ghost");
        excluir.setOnAction(e -> excluirRegistro(t, conteudo));
        Modal.detalhes(pagina.getScene().getWindow(), "Detalhes da transação", conteudo, excluir);
    }

    private void excluirRegistro(Transacao t, VBox detalhes) {
        var janela = detalhes.getScene().getWindow();
        Label avisoExclusao = Modal.rotulo("O registro será removido do PostgreSQL. A transferência na rede permanece.", "modal-mensagem");
        Modal.formulario(janela, "Excluir registro local", null, avisoExclusao, "Excluir registro", true, null,
                resposta -> executar(() -> {
                    contexto.getTransacaoService().removerRegistro(t.getId());
                    return null;
                }, ignorado -> {
                    resposta.concluir();
                    janela.hide();
                    if (!ativa()) return;
                    notificar(Notificacoes.Tipo.SUCESSO, "Registro local removido", "Histórico atualizado no PostgreSQL.");
                    carregarHistorico();
                }, erro -> {
                    registrar("Falha ao excluir registro", erro);
                    resposta.falhar("Não foi possível excluir o registro no PostgreSQL.");
                }));
    }

    private VBox dadoCopiavel(String titulo, Label valor, Label retornoCopia) {
        valor.setWrapText(true);
        valor.getStyleClass().add("monoespacado");
        if (!presente(valor.getText())) valor.setText(INDISPONIVEL);
        Button copiar = Icone.COPIAR.botao("Copiar " + titulo.toLowerCase(java.util.Locale.ROOT));
        Runnable atualizar = () -> copiar.setDisable(!presente(valor.getText())
                || INDISPONIVEL.equals(valor.getText()) || valor.getText().equals("Consultando endereço…"));
        valor.textProperty().addListener((obs, antes, depois) -> atualizar.run());
        atualizar.run();
        copiar.setOnAction(e -> retornoCopia.setText(copiar(valor.getText()) ? "Copiado." : "Não foi possível copiar."));
        return new VBox(3, Modal.rotulo(titulo, "texto-mudo"), new HBox(6, valor, copiar));
    }

    private static VBox dado(String titulo, String texto, boolean codigo) {
        return new VBox(3, Modal.rotulo(titulo, "texto-mudo"),
                Modal.rotulo(presente(texto) ? texto : INDISPONIVEL, codigo ? "monoespacado" : "modal-mensagem"));
    }

    private void atualizarAcoes() {
        boolean temOrigem = seletorOrigem.getValue() != null;
        botaoEnviar.setDisable(enviando || !temOrigem);
        seletorOrigem.setDisable(enviando || seletorOrigem.getItems().isEmpty());
        campoDestino.setDisable(enviando);
        campoValor.setDisable(enviando);
        botaoRecarregar.setDisable(carregandoHistorico || enviando);
        botaoAtualizarPendentes.setDisable(carregandoHistorico || enviando || carteiras.isEmpty());
        filtroCarteira.setDisable(carregandoHistorico || !carteirasDisponiveis);
        filtroStatus.setDisable(carregandoHistorico || !carteirasDisponiveis);
        Transacao selecionada = tabelaTransacoes.getSelectionModel().getSelectedItem();
        botaoDetalhes.setDisable(carregandoHistorico || selecionada == null);
        botaoCopiarHash.setDisable(selecionada == null || !presente(selecionada.getHash()));
    }

    private boolean ativa() {
        return pagina.getScene() != null && contexto != null && perfil == contexto.getUsuarioAtivo();
    }

    private void resultadoEnvio(Notificacoes.Tipo tipo, String titulo, String mensagem, String estilo) {
        feedbackEnvio(mensagem, estilo);
        notificar(tipo, titulo, mensagem);
    }

    private void feedbackEnvio(String texto, String estilo) {
        campoInvalido = null;
        retornoEnvio.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        retornoEnvio.getStyleClass().add(estilo);
        retornoEnvio.setText(texto);
    }

    private void limparValidacao(TextField campo) {
        if (campoInvalido == campo) feedbackEnvio("", "texto-mudo");
    }

    private void notificar(Notificacoes.Tipo tipo, String titulo, String mensagem) {
        aplicacao.notificacoes().mostrar(tipo, titulo, mensagem);
    }

    private void copiarNaPagina(String hash) {
        boolean copiado = copiar(hash);
        notificar(copiado ? Notificacoes.Tipo.SUCESSO : Notificacoes.Tipo.ERRO,
                copiado ? "Hash copiado" : "Falha ao copiar", copiado ? "O hash completo foi copiado." : "Tente novamente.");
    }

    private static boolean copiar(String texto) {
        if (!presente(texto)) return false;
        ClipboardContent conteudo = new ClipboardContent();
        conteudo.putString(texto);
        return Clipboard.getSystemClipboard().setContent(conteudo);
    }

    private static boolean mesmaCarteira(Carteira atual, Carteira anterior) {
        return atual != null && anterior != null && Objects.equals(atual.getId(), anterior.getId());
    }

    private static String rotuloCarteira(Carteira carteira) {
        String nome = presente(carteira.getApelido()) ? carteira.getApelido() : "Carteira";
        return nome + " (" + abreviar(carteira.getEndereco()) + ")";
    }

    private static String abreviar(String codigo) {
        if (!presente(codigo)) return "—";
        return codigo.length() <= 14 ? codigo : codigo.substring(0, 6) + "…" + codigo.substring(codigo.length() - 4);
    }

    private static boolean presente(String texto) {
        return texto != null && !texto.isBlank();
    }

    private static String formatarData(Transacao t) {
        return t.getDataHora() == null ? "—" : DATA.format(t.getDataHora());
    }

    static BigDecimal interpretarValor(String texto) {
        BigDecimal valor = new BigDecimal(texto.trim().replace(',', '.'));
        // O registro da transferência usa NUMERIC(38,18).
        if (valor.signum() <= 0 || valor.precision() - (long) valor.scale() > 20) {
            throw new IllegalArgumentException("Valor fora do intervalo.");
        }
        ConversorUnidades.ethParaWei(valor);
        return valor;
    }

    static String formatarEth(BigDecimal valor) {
        return valor == null ? "—" : valor.stripTrailingZeros().toPlainString().replace('.', ',') + " ETH";
    }

    private static void registrar(String operacao, Throwable erro) {
        LOGGER.warning(() -> operacao + " [" + erro.getClass().getSimpleName() + "]");
    }

    private static <T> Task<T> executar(Callable<T> operacao, Consumer<T> sucesso, Consumer<Throwable> falha) {
        Task<T> tarefa = new Task<>() {
            @Override protected T call() throws Exception { return operacao.call(); }
        };
        tarefa.setOnSucceeded(e -> sucesso.accept(tarefa.getValue()));
        tarefa.setOnFailed(e -> falha.accept(tarefa.getException()));
        Thread thread = new Thread(tarefa, "transacoes-ui");
        thread.setDaemon(true);
        thread.start();
        return tarefa;
    }
}
