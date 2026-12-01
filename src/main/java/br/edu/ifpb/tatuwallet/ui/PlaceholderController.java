package br.edu.ifpb.tatuwallet.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Controller genérico das páginas placeholder de funcionalidades que ainda não foram
 * implementadas nesta etapa (Usuários, Carteiras, Saldos, Transações, Cotações,
 * Movimentações Fiat e Favoritos).
 *
 * <p>Recebe os metadados da página a partir de {@link Pagina} e preenche o conteúdo estático.
 * Nenhum dado é inventado: o placeholder apenas descreve os casos de uso que serão
 * conectados aos services existentes nas próximas etapas.</p>
 */
public class PlaceholderController implements TelaController {

    @FXML
    private Label chipCasosUso;
    @FXML
    private Label tituloPlaceholder;
    @FXML
    private Label descricaoPlaceholder;
    @FXML
    private VBox listaRecursos;

    /**
     * Preenche a tela com os metadados da página informada.
     *
     * @param pagina página representada por este placeholder
     */
    public void configurar(Pagina pagina) {
        if (pagina == null) {
            return;
        }
        chipCasosUso.setText(pagina.getFaixaCasosUso() == null ? "" : pagina.getFaixaCasosUso());
        tituloPlaceholder.setText(pagina.getTitulo());
        descricaoPlaceholder.setText(pagina.getDescricao() == null ? "" : pagina.getDescricao());

        listaRecursos.getChildren().clear();
        for (String recurso : pagina.getRecursos()) {
            Label item = new Label("•  " + recurso);
            item.getStyleClass().add("item-lista");
            item.setWrapText(true);
            listaRecursos.getChildren().add(item);
        }
    }
}

