package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.UsuarioService;
import br.edu.ifpb.tatuwallet.service.VinculosUsuario;

import java.util.List;

/**
 * Menu de casos de uso de usuários (UC-01 a UC-04).
 */
public class MenuUsuarios {

    private final UsuarioService usuarioService;
    private final Console console;

    public MenuUsuarios(UsuarioService usuarioService, Console console) {
        this.usuarioService = usuarioService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "USUÁRIOS", List.of(
                    "Cadastrar usuário (UC-01)",
                    "Listar usuários (UC-02)",
                    "Alterar usuário (UC-03)",
                    "Remover usuário (UC-04)"
            ));
            switch (opcao) {
                case 1 -> UiUtils.executar(console, this::cadastrar);
                case 2 -> UiUtils.executar(console, this::listar);
                case 3 -> UiUtils.executar(console, this::alterar);
                case 4 -> UiUtils.executar(console, this::remover);
                default -> { }
            }
        } while (opcao != 0);
    }

    private void cadastrar() {
        String nome = console.lerTexto("Nome:");
        String email = console.lerTexto("E-mail:");
        Usuario criado = usuarioService.inserir(nome, email);
        console.getOut().println("Usuário cadastrado com ID " + criado.getId() + ".");
    }

    private void listar() {
        List<Usuario> usuarios = usuarioService.listar();
        if (usuarios.isEmpty()) {
            console.getOut().println("Não há usuários cadastrados.");
            return;
        }
        List<List<String>> linhas = usuarios.stream()
                .map(u -> List.of(String.valueOf(u.getId()), u.getNome(), u.getEmail()))
                .toList();
        console.imprimirTabela(List.of("ID", "Nome", "E-mail"), linhas);
    }

    private void alterar() {
        Usuario usuario = selecionarUsuario("Selecione o usuário a alterar");
        if (usuario == null) {
            return;
        }
        console.getOut().println("Dados atuais: " + usuario.getNome() + " <" + usuario.getEmail() + ">");
        String nome = console.lerTexto("Novo nome:");
        String email = console.lerTexto("Novo e-mail:");
        Usuario alterado = usuarioService.alterar(usuario.getId(), nome, email);
        console.getOut().println("Usuário " + alterado.getId() + " alterado com sucesso.");
    }

    private void remover() {
        Usuario usuario = selecionarUsuario("Selecione o usuário a remover");
        if (usuario == null) {
            return;
        }
        console.getOut().println("Dados do usuário:");
        console.getOut().println("  ID: " + usuario.getId());
        console.getOut().println("  Nome: " + usuario.getNome());
        console.getOut().println("  E-mail: " + usuario.getEmail());

        VinculosUsuario vinculos = usuarioService.vinculos(usuario.getId());
        if (vinculos.carteiras() > 0 || vinculos.favoritos() > 0 || vinculos.movimentacoes() > 0) {
            console.getOut().println("ATENÇÃO: a exclusão apagará em cascata:");
            console.getOut().println("  - " + vinculos.carteiras() + " carteira(s)");
            console.getOut().println("  - " + vinculos.favoritos() + " favorito(s)");
            console.getOut().println("  - " + vinculos.movimentacoes() + " movimentação(ões) fiat");
        }

        if (console.confirmar("Confirma a exclusão do usuário")) {
            usuarioService.remover(usuario.getId());
            console.getOut().println("Usuário removido com sucesso.");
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
        int indice = console.escolherOpcao(titulo, opcoes);
        return usuarios.get(indice - 1);
    }
}
