package br.edu.ifpb.tatuwallet.ui;

import java.util.List;

/**
 * Catálogo das páginas exibidas na interface gráfica.
 *
 * <p>Centraliza título, subtítulo, recurso FXML e metadados usados pela navegação lateral
 * e pelos placeholders das funcionalidades ainda não implementadas nesta etapa.</p>
 */
public enum Pagina {

    DASHBOARD(
            "Início",
            "Visão geral",
            "/fxml/DashboardView.fxml",
            null,
            null,
            List.of()
    ),
    USUARIOS(
            "Usuários",
            "Gerencie quem usa o Tatu Wallet",
            "/fxml/UsuariosView.fxml",
            "UC-01 a UC-04",
            "Cadastro e manutenção dos usuários, com aviso de exclusão em cascata antes da remoção.",
            List.of("Cadastrar usuário", "Listar usuários", "Alterar usuário", "Remover usuário")
    ),
    CARTEIRAS(
            "Carteiras",
            "Gerencie seus ativos",
            "/fxml/CarteirasView.fxml",
            "UC-05 a UC-12",
            "Carteiras do perfil ativo, consulta de saldo on-chain e histórico de snapshots.",
            List.of("Criar ou importar carteira", "Editar ou excluir carteira",
                    "Consultar saldo on-chain", "Registrar, listar, editar ou remover snapshots")
    ),
    SALDOS(
            "Saldos",
            "Acompanhe saldos on-chain",
            "/fxml/SaldosView.fxml",
            "UC-09 a UC-12",
            "Consulta de saldo no Anvil e registro de snapshots históricos por carteira e ativo.",
            List.of("Registrar snapshot de saldo", "Consultar saldo on-chain", "Listar snapshots", "Alterar snapshot")
    ),
    TRANSACOES(
            "Transações",
            "Envie e acompanhe transações",
            "/fxml/TransacoesView.fxml",
            "UC-13 a UC-16",
            "Envio de transações pela pool do Anvil e acompanhamento do histórico e status.",
            List.of("Enviar transação", "Histórico de transações", "Atualizar status", "Atualizar pendentes")
    ),
    COTACOES(
            "Criptomoedas",
            "Registre preços das criptomoedas",
            "/fxml/CotacoesView.fxml",
            "UC-17 a UC-20",
            "Manutenção manual de cotações, sem integração com API externa, conforme decisão do projeto.",
            List.of("Inserir cotação", "Listar cotações", "Alterar cotação", "Remover cotação")
    ),
    MOVIMENTACOES_FIAT(
            "Movimentações Fiat",
            "Controle entradas e saídas em moeda fiduciária",
            "/fxml/MovimentacoesFiatView.fxml",
            "UC-21 a UC-24",
            "Registro de movimentações fiduciárias vinculadas aos usuários, com natureza e valor.",
            List.of("Inserir movimentação", "Listar movimentações", "Alterar movimentação", "Remover movimentação")
    ),
    FAVORITOS(
            "Favoritos",
            "Acompanhe as criptomoedas de interesse",
            "/fxml/FavoritosView.fxml",
            "UC-25 a UC-28",
            "Gestão de criptomoedas favoritas por usuário, com visualização da última cotação registrada.",
            List.of("Inserir favorito", "Listar favoritos", "Alterar favorito", "Remover favorito")
    );

    private final String titulo;
    private final String subtitulo;
    private final String recursoFxml;
    private final String faixaCasosUso;
    private final String descricao;
    private final List<String> recursos;

    Pagina(String titulo, String subtitulo, String recursoFxml,
           String faixaCasosUso, String descricao, List<String> recursos) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.recursoFxml = recursoFxml;
        this.faixaCasosUso = faixaCasosUso;
        this.descricao = descricao;
        this.recursos = recursos;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getSubtitulo() {
        return subtitulo;
    }

    public String getRecursoFxml() {
        return recursoFxml;
    }

    public String getFaixaCasosUso() {
        return faixaCasosUso;
    }

    public String getDescricao() {
        return descricao;
    }

    public List<String> getRecursos() {
        return recursos;
    }

    public boolean isPlaceholder() {
        return faixaCasosUso != null;
    }
}
