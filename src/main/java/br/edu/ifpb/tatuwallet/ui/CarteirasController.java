package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.VinculosCarteira;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;

public class CarteirasController implements TelaController {
    @FXML private TableView<Carteira> tabelaCarteiras;
    @FXML private TableColumn<Carteira, String> colunaProprietario, colunaEndereco, colunaApelido;
    @FXML private TableColumn<Carteira, TipoCarteira> colunaTipo;
    @FXML private TableColumn<Carteira, Void> colunaAcoes;
    @FXML private Label rotuloResumo, rotuloStatus;
    @FXML private Button botaoNovo;

    private AplicacaoController aplicacao;
    private boolean carregando;
    private boolean salvando;
    private boolean removendo;
    private boolean abrirCadastroAoCarregar;

    void prepararCadastro() {
        abrirCadastroAoCarregar = true;
    }

    @FXML
    public void initialize() {
        colunaProprietario.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(
                d.getValue().getUsuario() != null ? d.getValue().getUsuario().getNome() : "-"));
        colunaEndereco.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getEndereco()));
        colunaTipo.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getTipo()));
        Indicadores.usarEm(colunaTipo);
        colunaApelido.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().getApelido()));
        colunaEndereco.setCellFactory(c -> criarCelulaEndereco());
        colunaAcoes.setCellFactory(c -> criarAcoes());
    }

    @Override
    public void setAplicacao(AplicacaoController aplicacao) {
        this.aplicacao = aplicacao;
    }

    @Override
    public void aoAbrir() {
        carregar();
    }

    private void carregar() {
        if (carregando || aplicacao == null) {
            return;
        }
        carregando = true;
        atualizarEstadoBotoes();
        rotuloResumo.setText("Carregando carteiras do PostgreSQL...");

        Task<List<Carteira>> tarefa = new Task<>() {
            @Override
            protected List<Carteira> call() {
                return aplicacao.getContexto().getCarteiraService()
                        .listarPorUsuario(aplicacao.getContexto().getUsuarioAtivo().getId());
            }
        };
        tarefa.setOnSucceeded(e -> {
            carregando = false;
            atualizarEstadoBotoes();
            List<Carteira> itens = tarefa.getValue();
            tabelaCarteiras.getItems().setAll(itens);
            rotuloResumo.setText(itens.isEmpty()
                    ? "Nenhuma carteira cadastrada."
                    : itens.size() + " carteira(s) cadastrada(s).");
            if (abrirCadastroAoCarregar && tabelaCarteiras.getScene() != null) {
                abrirCadastroAoCarregar = false;
                aoCadastrar();
            }
        });
        tarefa.setOnFailed(e -> {
            carregando = false;
            atualizarEstadoBotoes();
            rotuloResumo.setText("Falha ao carregar carteiras.");
            status(Dialogos.mensagemDeErro(tarefa.getException()), "texto-erro");
        });
        iniciarThread(tarefa, "carteiras-listagem");
    }

    @FXML
    private void aoCadastrar() {
        abrirDialogo(null);
    }

    private void abrirDialogo(Carteira existente) {
        if (carregando || salvando || aplicacao == null) {
            return;
        }
        if (existente != null) {
            new CarteiraDialog(janela(), existente, List.of(existente.getUsuario()))
                    .showAndWait()
                    .ifPresent(dados -> salvar(existente, dados));
            return;
        }

        carregando = true;
        atualizarEstadoBotoes();
        status("Carregando proprietários cadastrados...", "texto-mudo");

        Task<List<Usuario>> tarefa = new Task<>() {
            @Override
            protected List<Usuario> call() {
                return aplicacao.getContexto().getUsuarioService().listar();
            }
        };
        tarefa.setOnSucceeded(e -> {
            carregando = false;
            atualizarEstadoBotoes();
            if (tabelaCarteiras.getScene() == null) return;
            List<Usuario> usuarios = tarefa.getValue();
            if (usuarios.isEmpty()) {
                Alert alerta = new Alert(Alert.AlertType.INFORMATION,
                        "Cadastre um usuário antes de criar uma carteira.", ButtonType.OK);
                alerta.setTitle("Nenhum usuário");
                if (janela() != null) {
                    alerta.initOwner(janela());
                }
                alerta.showAndWait();
                return;
            }
            status("", "texto-mudo");
            Usuario ativo = aplicacao.getContexto().getUsuarioAtivo();
            new CarteiraDialog(janela(), null, usuarios, ativo)
                    .showAndWait()
                    .ifPresent(dados -> salvar(null, dados));
        });
        tarefa.setOnFailed(e -> {
            carregando = false;
            atualizarEstadoBotoes();
            if (tabelaCarteiras.getScene() == null) return;
            Dialogos.erro(janela(), "Falha ao carregar usuários", tarefa.getException());
            status(Dialogos.mensagemDeErro(tarefa.getException()), "texto-erro");
        });
        iniciarThread(tarefa, "carteiras-usuarios");
    }

    void salvar(Carteira existente, CarteiraDialog.Dados dados) {
        salvar(existente, dados, null, null);
    }

    void salvar(Carteira existente, CarteiraDialog.Dados dados,
                Consumer<Carteira> aoConcluir, Consumer<Throwable> aoFalhar) {
        if (salvando || aplicacao == null) {
            return;
        }
        salvando = true;
        atualizarEstadoBotoes();
        status(existente == null && dados.tipo() == TipoCarteira.CRIADA
                ? "Consultando Anvil e cadastrando carteira..."
                : "Salvando carteira...", "texto-mudo");

        CarteiraService carteiraService = aplicacao.getContexto().getCarteiraService();
        Task<Carteira> tarefa = new Task<>() {
            @Override
            protected Carteira call() {
                if (existente == null) {
                    if (dados.tipo() == TipoCarteira.CRIADA) {
                        return carteiraService.criarCarteiraAnvil(dados.usuario().getId(), dados.apelido());
                    }
                    return carteiraService.importarCarteira(
                            dados.usuario().getId(), dados.endereco(), dados.apelido());
                }
                return carteiraService.alterar(existente.getId(), dados.apelido());
            }
        };
        tarefa.setOnSucceeded(e -> {
            salvando = false;
            atualizarEstadoBotoes();
            Carteira resultado = tarefa.getValue();
            if (aoConcluir != null) {
                aoConcluir.accept(resultado);
            } else if (existente == null && resultado.getTipo() == TipoCarteira.CRIADA) {
                Dialogos.sucessoCarteiraCriada(janela(), resultado, dados.usuario());
                status("Carteira CRIADA cadastrada: " + resultado.getEndereco(), "texto-ok");
            } else {
                status(existente == null
                        ? "Carteira importada com sucesso."
                        : "Carteira atualizada com sucesso.", "texto-ok");
            }
            carregar();
        });
        tarefa.setOnFailed(e -> {
            salvando = false;
            atualizarEstadoBotoes();
            Throwable erro = tarefa.getException();
            if (aoFalhar != null) {
                aoFalhar.accept(erro);
            } else {
                Dialogos.erro(janela(), "Falha ao salvar carteira", erro);
            }
            status(Dialogos.mensagemDeErro(erro), "texto-erro");
        });
        iniciarThread(tarefa, "carteiras-salvar");
    }

    private void remover(Carteira carteira) {
        if (carregando || salvando || removendo || aplicacao == null) {
            return;
        }
        removendo = true;
        atualizarEstadoBotoes();
        status("Consultando vínculos da carteira...", "texto-mudo");

        Task<VinculosCarteira> tarefaVinculos = new Task<>() {
            @Override
            protected VinculosCarteira call() {
                return aplicacao.getContexto().getCarteiraService().vinculos(carteira.getId());
            }
        };
        tarefaVinculos.setOnSucceeded(evento -> {
            VinculosCarteira vinculos = tarefaVinculos.getValue();
            String aviso = "A carteira " + carteira.getEndereco() + " será removida.\n\nVínculos existentes: "
                    + vinculos.snapshots() + " snapshot(s) e " + vinculos.transacoes() + " transação(ões).\n"
                    + "Os registros vinculados também serão removidos. Deseja continuar?";
            if (!Dialogos.confirmarRemocao(janela(), "Remover carteira", aviso)) {
                removendo = false;
                atualizarEstadoBotoes();
                status("Exclusão cancelada.", "texto-mudo");
                return;
            }

            Task<Void> tarefaRemocao = new Task<>() {
                @Override
                protected Void call() {
                    aplicacao.getContexto().getCarteiraService().remover(carteira.getId());
                    return null;
                }
            };
            tarefaRemocao.setOnSucceeded(e -> {
                removendo = false;
                atualizarEstadoBotoes();
                status("Carteira removida com sucesso.", "texto-ok");
                carregar();
            });
            tarefaRemocao.setOnFailed(e -> finalizarFalhaRemocao(tarefaRemocao.getException()));
            iniciarThread(tarefaRemocao, "carteiras-remocao");
        });
        tarefaVinculos.setOnFailed(evento -> finalizarFalhaRemocao(tarefaVinculos.getException()));
        iniciarThread(tarefaVinculos, "carteiras-vinculos");
    }

    private void finalizarFalhaRemocao(Throwable erro) {
        removendo = false;
        atualizarEstadoBotoes();
        Dialogos.erro(janela(), "Falha ao remover carteira", erro);
        status(Dialogos.mensagemDeErro(erro), "texto-erro");
    }

    private TableCell<Carteira, String> criarCelulaEndereco() {
        return new TableCell<>() {
            private final Label texto = new Label();
            private final Button copiar = Icone.COPIAR.botao("Copiar endereço");
            private final HBox caixa = new HBox(6, texto, copiar);
            {
                texto.setMaxWidth(170);
                texto.getStyleClass().add("monoespacado");
                copiar.setOnAction(e -> {
                    Carteira carteira = getTableView().getItems().get(getIndex());
                    copiarParaAreaDeTransferencia(carteira.getEndereco());
                });
            }

            @Override
            protected void updateItem(String valor, boolean vazio) {
                super.updateItem(valor, vazio);
                if (vazio || valor == null) {
                    setGraphic(null);
                } else {
                    texto.setText(valor);
                    texto.setTooltip(new Tooltip(valor));
                    setGraphic(caixa);
                }
            }
        };
    }

    private TableCell<Carteira, Void> criarAcoes() {
        Button editar = new Button("Editar");
        Button excluir = new Button("Excluir");
        editar.getStyleClass().addAll("btn-secondary", "botao-acao");
        excluir.getStyleClass().addAll("btn-danger", "botao-perigoso");
        HBox botoes = new HBox(8, editar, excluir);
        return new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean vazio) {
                super.updateItem(item, vazio);
                Carteira c = vazio ? null : getTableRow().getItem();
                if (c == null) {
                    setGraphic(null);
                } else {
                    editar.setOnAction(e -> abrirDialogo(c));
                    excluir.setOnAction(e -> remover(c));
                    setGraphic(botoes);
                }
            }
        };
    }

    private void copiarParaAreaDeTransferencia(String texto) {
        ClipboardContent conteudo = new ClipboardContent();
        conteudo.putString(texto);
        boolean copiado = Clipboard.getSystemClipboard().setContent(conteudo);
        if (aplicacao != null) {
            aplicacao.notificacoes().mostrar(copiado ? Notificacoes.Tipo.SUCESSO : Notificacoes.Tipo.ERRO,
                    copiado ? "Endereço copiado" : "Falha ao copiar",
                    copiado ? "O endereço completo está na área de transferência."
                            : "Tente copiar o endereço novamente.");
        }
    }

    private void atualizarEstadoBotoes() {
        if (botaoNovo != null) {
            botaoNovo.setDisable(carregando || salvando || removendo);
        }
    }

    private void status(String texto, String classe) {
        if (rotuloStatus == null) {
            return;
        }
        rotuloStatus.getStyleClass().removeAll("texto-erro", "texto-ok", "texto-mudo");
        rotuloStatus.getStyleClass().add(classe);
        rotuloStatus.setText(texto);
    }

    private Window janela() {
        return tabelaCarteiras == null || tabelaCarteiras.getScene() == null
                ? null
                : tabelaCarteiras.getScene().getWindow();
    }

    private void iniciarThread(Task<?> tarefa, String nome) {
        Thread thread = new Thread(tarefa, nome);
        thread.setDaemon(true);
        thread.start();
    }

    boolean isSalvando() {
        return salvando;
    }
}
