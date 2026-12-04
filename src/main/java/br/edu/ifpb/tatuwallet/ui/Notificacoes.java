package br.edu.ifpb.tatuwallet.ui;

import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Caixa de notificações da sessão. Os chamadores fornecem apenas mensagens de interface. */
final class Notificacoes {
    enum Tipo {
        SUCESSO(Icone.SUCESSO, "Sucesso", 5),
        INFORMACAO(Icone.INFORMACAO, "Informação", 5),
        ATENCAO(Icone.ATENCAO, "Atenção", 0),
        ERRO(Icone.ERRO, "Erro", 0);

        private final Icone icone;
        private final String descricao;
        private final int segundos;

        Tipo(Icone icone, String descricao, int segundos) {
            this.icone = icone;
            this.descricao = descricao;
            this.segundos = segundos;
        }
    }

    private static final int LIMITE = 3;
    private final VBox area;
    private final Map<HBox, PauseTransition> exibidas = new LinkedHashMap<>();

    Notificacoes(VBox area) {
        this.area = area;
    }

    void mostrar(Tipo tipo, String titulo, String mensagem) {
        if (exibidas.size() >= LIMITE) {
            HBox maisAntiga = exibidas.entrySet().stream()
                    .filter(item -> item.getValue() != null)
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElseGet(() -> exibidas.keySet().iterator().next());
            dispensar(maisAntiga);
        }

        Label rotuloTipo = Modal.rotulo(tipo.descricao, "notificacao-tipo");
        Label rotuloTitulo = Modal.rotulo(titulo, "notificacao-titulo");
        Label rotuloMensagem = Modal.rotulo(mensagem, "texto-mudo");
        VBox texto = new VBox(3, rotuloTipo, rotuloTitulo, rotuloMensagem);
        HBox.setHgrow(texto, Priority.ALWAYS);
        Button fechar = Icone.FECHAR.botao("Dispensar notificação");
        HBox cartao = new HBox(9, tipo.icone.criar(), texto, fechar);
        cartao.getStyleClass().addAll("notificacao", "notificacao-" + tipo.name().toLowerCase(Locale.ROOT));
        cartao.setAlignment(Pos.TOP_LEFT);
        fechar.setOnAction(evento -> dispensar(cartao));
        area.getChildren().add(0, cartao);

        PauseTransition temporizador = null;
        if (tipo.segundos > 0) {
            temporizador = new PauseTransition(Duration.seconds(tipo.segundos));
            temporizador.setOnFinished(evento -> dispensar(cartao));
            temporizador.play();
        }
        exibidas.put(cartao, temporizador);
    }

    void limpar() {
        while (!exibidas.isEmpty()) {
            dispensar(exibidas.keySet().iterator().next());
        }
    }

    private void dispensar(HBox cartao) {
        PauseTransition temporizador = exibidas.remove(cartao);
        if (temporizador != null) {
            temporizador.stop();
        }
        area.getChildren().remove(cartao);
    }
}
