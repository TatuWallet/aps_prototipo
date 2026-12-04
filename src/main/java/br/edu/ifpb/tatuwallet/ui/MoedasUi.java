package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.IntegridadeReferencialException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;
import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class MoedasUi {
    private static final PseudoClass FAVORITADO = PseudoClass.getPseudoClass("favoritado");
    // Leituras em outra tela aguardam escritas já iniciadas no Dashboard ou no catálogo.
    private static final Executor PERSISTENCIA = Executors.newSingleThreadExecutor(acao -> {
        Thread thread = new Thread(acao, "persistencia-criptomoedas");
        thread.setDaemon(true);
        return thread;
    });

    private MoedasUi() { }

    record Moeda(Criptomoeda cripto, PrecoHistorico cotacao, Long favoritoId) { }

    static List<Moeda> consultar(ContextoAplicacao contexto, Long usuarioId) {
        List<Criptomoeda> moedas = contexto.getCriptomoedaService().listar();
        if (moedas.isEmpty()) return List.of();
        Map<Long, PrecoHistorico> cotacoes = contexto.getCotacaoService().listarUltimasPorCriptomoeda().stream()
                .collect(Collectors.toMap(cotacao -> cotacao.getCriptomoeda().getId(), cotacao -> cotacao));
        Map<Long, Long> favoritos = contexto.getFavoritoService().listarRegistrosPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(favorito -> favorito.getCriptomoeda().getId(), favorito -> favorito.getId()));
        return moedas.stream().map(moeda -> new Moeda(moeda, cotacoes.get(moeda.getId()),
                favoritos.get(moeda.getId()))).toList();
    }

    static Long alternarFavorito(ContextoAplicacao contexto, Long usuarioId, Moeda moeda) {
        if (moeda.favoritoId() == null) {
            return contexto.getFavoritoService().inserir(usuarioId, moeda.cripto().getId()).getId();
        }
        contexto.getFavoritoService().remover(moeda.favoritoId());
        return null;
    }

    static Label avatar(String simbolo) {
        Label avatar = new Label(simbolo.substring(0, simbolo.offsetByCodePoints(0,
                Math.min(2, simbolo.codePointCount(0, simbolo.length())))));
        int cor = switch (simbolo.toUpperCase(Locale.ROOT)) {
            case "ETH" -> 0;
            case "BTC" -> 1;
            case "USDC", "USDT" -> 2;
            case "SOL" -> 3;
            default -> Math.floorMod(simbolo.hashCode(), 4);
        };
        avatar.getStyleClass().addAll("dashboard-avatar", "dashboard-avatar-" + cor);
        return avatar;
    }

    static void configurarEstrela(Button estrela, Criptomoeda moeda, Long favoritoId, Runnable acao) {
        boolean favoritada = favoritoId != null;
        String texto = (favoritada ? "Remover dos favoritos: " : "Adicionar aos favoritos: ") + moeda.getSimbolo();
        estrela.pseudoClassStateChanged(FAVORITADO, favoritada);
        estrela.setAccessibleText(texto);
        estrela.getTooltip().setText(texto);
        estrela.setOnAction(evento -> acao.run());
    }

    static String reais(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
        formato.setMaximumFractionDigits(8);
        return formato.format(valor);
    }

    static void formulario(Window janela, ContextoAplicacao contexto, Criptomoeda existente,
                           BooleanSupplier ativo, Consumer<Criptomoeda> sucesso) {
        boolean edicao = existente != null;
        TextField simbolo = new TextField(edicao ? existente.getSimbolo() : "");
        TextField nome = new TextField(edicao ? existente.getNome() : "");
        simbolo.setId("moeda-simbolo");
        nome.setId("moeda-nome");
        VBox campos = new VBox(12, campo("Símbolo", simbolo), campo("Nome", nome));
        Modal.formulario(janela, edicao ? "Editar criptomoeda" : "Nova criptomoeda", null, campos,
                edicao ? "Salvar alterações" : "Cadastrar", false, null, resposta -> {
                    String codigo = simbolo.getText();
                    String descricao = nome.getText();
                    executar(() -> edicao
                                    ? contexto.getCriptomoedaService().alterar(existente.getId(), codigo, descricao)
                                    : contexto.getCriptomoedaService().cadastrar(codigo, descricao),
                            moeda -> {
                                resposta.concluir();
                                if (ativo.getAsBoolean()) sucesso.accept(moeda);
                            }, erro -> resposta.falhar(mensagem(erro, "Não foi possível salvar a criptomoeda no PostgreSQL.")));
                });
    }

    static VBox campo(String titulo, Control controle) {
        Label rotulo = new Label(titulo);
        rotulo.setLabelFor(controle);
        return new VBox(5, rotulo, controle);
    }

    static String mensagem(Throwable erro, String alternativa) {
        if (erro instanceof IntegridadeReferencialException) {
            return "A operação está bloqueada por registros vinculados no PostgreSQL.";
        }
        if (erro instanceof ValidacaoException || erro instanceof RegistroDuplicadoException) {
            return erro.getMessage();
        }
        return alternativa;
    }

    static <T> Task<T> executar(Callable<T> trabalho, Consumer<T> sucesso, Consumer<Throwable> falha) {
        Task<T> tarefa = new Task<>() {
            @Override protected T call() throws Exception {
                return trabalho.call();
            }
        };
        tarefa.setOnSucceeded(evento -> sucesso.accept(tarefa.getValue()));
        tarefa.setOnFailed(evento -> falha.accept(tarefa.getException()));
        PERSISTENCIA.execute(tarefa);
        return tarefa;
    }
}
