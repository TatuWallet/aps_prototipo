package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.Favorito;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CriptomoedaService;
import br.edu.ifpb.tatuwallet.service.FavoritoComCotacao;
import br.edu.ifpb.tatuwallet.service.FavoritoService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;

import java.util.List;

/**
 * Menu de casos de uso de favoritos (UC-25 a UC-28).
 */
public class MenuFavoritos {

    private final FavoritoService favoritoService;
    private final UsuarioService usuarioService;
    private final CriptomoedaService criptomoedaService;
    private final Console console;

    public MenuFavoritos(FavoritoService favoritoService, UsuarioService usuarioService,
                         CriptomoedaService criptomoedaService, Console console) {
        this.favoritoService = favoritoService;
        this.usuarioService = usuarioService;
        this.criptomoedaService = criptomoedaService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "FAVORITOS", List.of(
                    "Inserir favorito (UC-25)",
                    "Listar favoritos por usuário (UC-26)",
                    "Alterar favorito (UC-27)",
                    "Remover favorito (UC-28)"
            ));
            switch (opcao) {
                case 1 -> UiUtils.executar(console, this::inserir);
                case 2 -> UiUtils.executar(console, this::listar);
                case 3 -> UiUtils.executar(console, this::alterar);
                case 4 -> UiUtils.executar(console, this::remover);
                default -> { }
            }
        } while (opcao != 0);
    }

    private void inserir() {
        Usuario usuario = selecionarUsuario("Selecione o usuário");
        if (usuario == null) return;
        Criptomoeda cripto = selecionarCriptomoeda("Selecione a criptomoeda");
        if (cripto == null) return;
        Favorito criado = favoritoService.inserir(usuario.getId(), cripto.getId());
        console.getOut().println("Favorito cadastrado com ID " + criado.getId() + ".");
    }

    private void listar() {
        Usuario usuario = selecionarUsuario("Selecione o usuário");
        if (usuario == null) return;
        List<FavoritoComCotacao> favoritos = favoritoService.listarPorUsuario(usuario.getId());
        if (favoritos.isEmpty()) {
            console.getOut().println("Nenhum favorito encontrado para este usuário.");
            return;
        }
        List<List<String>> linhas = favoritos.stream()
                .map(fc -> {
                    Favorito f = fc.favorito();
                    String preco = fc.cotacaoAtual()
                            .map(c -> UiUtils.formatarEth(c.getPreco()) + " (" + UiUtils.formatarDataHora(c.getDataHora()) + ")")
                            .orElse("Sem cotação");
                    return List.of(
                            String.valueOf(f.getId()),
                            f.getCriptomoeda().getSimbolo(),
                            f.getCriptomoeda().getNome(),
                            preco);
                })
                .toList();
        console.imprimirTabela(List.of("ID", "Símbolo", "Nome", "Última cotação"), linhas);
    }

    private void alterar() {
        Usuario usuario = selecionarUsuario("Selecione o usuário dono do favorito");
        if (usuario == null) return;
        Favorito favorito = selecionarFavoritoDoUsuario(usuario, "Selecione o favorito a alterar");
        if (favorito == null) return;
        Criptomoeda nova = selecionarCriptomoeda("Selecione a nova criptomoeda");
        if (nova == null) return;
        Favorito alterado = favoritoService.alterar(favorito.getId(), nova.getId());
        console.getOut().println("Favorito " + alterado.getId() + " alterado com sucesso.");
    }

    private void remover() {
        Usuario usuario = selecionarUsuario("Selecione o usuário dono do favorito");
        if (usuario == null) return;
        Favorito favorito = selecionarFavoritoDoUsuario(usuario, "Selecione o favorito a remover");
        if (favorito == null) return;
        console.getOut().println("Favorito: ID " + favorito.getId() + " - "
                + favorito.getCriptomoeda().getSimbolo() + " (" + favorito.getCriptomoeda().getNome() + ")");
        if (console.confirmar("Confirma a exclusão do favorito")) {
            favoritoService.remover(favorito.getId());
            console.getOut().println("Favorito removido com sucesso.");
        } else {
            console.getOut().println("Exclusão cancelada.");
        }
    }

    private Usuario selecionarUsuario(String titulo) {
        List<Usuario> usuarios = usuarioService.listar();
        if (usuarios.isEmpty()) {
            console.getOut().println("Não há usuários cadastrados.");
            return null;
        }
        List<String> opcoes = usuarios.stream()
                .map(u -> u.getId() + " - " + u.getNome() + " (" + u.getEmail() + ")")
                .toList();
        return usuarios.get(console.escolherOpcao(titulo, opcoes) - 1);
    }

    private Criptomoeda selecionarCriptomoeda(String titulo) {
        List<Criptomoeda> criptos = criptomoedaService.listar();
        if (criptos.isEmpty()) {
            console.getOut().println("Não há criptomoedas cadastradas.");
            return null;
        }
        List<String> opcoes = criptos.stream()
                .map(c -> c.getId() + " - " + c.getSimbolo() + " (" + c.getNome() + ")")
                .toList();
        return criptos.get(console.escolherOpcao(titulo, opcoes) - 1);
    }

    private Favorito selecionarFavoritoDoUsuario(Usuario usuario, String titulo) {
        List<FavoritoComCotacao> favoritos = favoritoService.listarPorUsuario(usuario.getId());
        if (favoritos.isEmpty()) {
            console.getOut().println("Este usuário não possui favoritos.");
            return null;
        }
        List<String> opcoes = favoritos.stream()
                .map(fc -> fc.favorito().getId() + " - " + fc.favorito().getCriptomoeda().getSimbolo())
                .toList();
        return favoritos.get(console.escolherOpcao(titulo, opcoes) - 1).favorito();
    }
}
