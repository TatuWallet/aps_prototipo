package br.edu.ifpb.tatuwallet.ui;

/**
 * Contrato comum das telas carregadas dentro da área central da janela principal.
 *
 * <p>A navegação centralizada ({@link AplicacaoController}) injeta a referência da janela
 * em cada tela ({@link #setAplicacao}) e avisa quando a tela é exibida
 * ({@link #aoAbrir}), momento adequado para carregar dados reais.</p>
 */
public interface TelaController {

    /**
     * Injeta a referência da janela principal, permitindo navegar entre telas e acessar
     * os services compartilhados (injeção manual de dependências).
     */
    default void setAplicacao(AplicacaoController aplicacao) {
        // sem ação padrão.
    }

    /**
     * Chamado sempre que a tela se torna visível. Implementações podem carregar dados reais
     * dos services sem bloquear a thread da interface.
     */
    default void aoAbrir() {
        // sem ação padrão.
    }
}
