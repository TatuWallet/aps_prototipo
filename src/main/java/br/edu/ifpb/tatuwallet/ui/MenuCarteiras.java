package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Carteira;
import br.edu.ifpb.tatuwallet.model.TipoCarteira;
import br.edu.ifpb.tatuwallet.model.Usuario;
import br.edu.ifpb.tatuwallet.service.CarteiraService;
import br.edu.ifpb.tatuwallet.service.UsuarioService;
import br.edu.ifpb.tatuwallet.service.VinculosCarteira;

import java.util.List;

/**
 * Menu de casos de uso de carteiras (UC-05 a UC-08).
 */
public class MenuCarteiras {

    private final CarteiraService carteiraService;
    private final UsuarioService usuarioService;
    private final Console console;

    public MenuCarteiras(CarteiraService carteiraService, UsuarioService usuarioService, Console console) {
        this.carteiraService = carteiraService;
        this.usuarioService = usuarioService;
        this.console = console;
    }

    public void executar() {
        int opcao;
        do {
            opcao = UiUtils.lerOpcaoMenu(console, "CARTEIRAS", List.of(
                    "Inserir carteira (UC-05)",
                    "Listar carteiras (UC-06)",
                    "Alterar carteira (UC-07)",
                    "Remover carteira (UC-08)"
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
        Usuario usuario = selecionarUsuario("Selecione o dono da carteira");
        if (usuario == null) {
            return;
        }
        int opcaoTipo = console.escolherOpcao("Tipo da carteira", List.of(
                "CRIADA — utilizar uma conta disponível do Anvil.",
                "IMPORTADA — informar endereço Ethereum manualmente."
        ));

        Carteira cadastrada;
        if (opcaoTipo == 1) {
            String apelido = console.lerTextoOpcional("Apelido (Enter para deixar vazio):");
            cadastrada = carteiraService.criarCarteiraAnvil(usuario.getId(), apelido);
        } else {
            String endereco = console.lerTexto("Endereço Ethereum (0x...):");
            String apelido = console.lerTextoOpcional("Apelido (Enter para deixar vazio):");
            cadastrada = carteiraService.importarCarteira(usuario.getId(), endereco, apelido);
        }

        exibirResumoCadastro(cadastrada, usuario);
    }

    private void exibirResumoCadastro(Carteira carteira, Usuario usuario) {
        console.getOut().println("Carteira cadastrada com sucesso (ID " + carteira.getId() + ").");
        console.getOut().println("  Proprietário: " + usuario.getNome() + " (" + usuario.getEmail() + ")");
        console.getOut().println("  Apelido: " + (carteira.getApelido() != null ? carteira.getApelido() : "-"));
        console.getOut().println("  Tipo: " + carteira.getTipo().name());
        console.getOut().println("  Endereço: " + carteira.getEndereco());
    }

    private void listar() {
        List<Carteira> carteiras = carteiraService.listar();
        if (carteiras.isEmpty()) {
            console.getOut().println("Não há carteiras cadastradas.");
            return;
        }
        List<List<String>> linhas = carteiras.stream()
                .map(c -> List.of(
                        String.valueOf(c.getId()),
                        String.valueOf(c.getUsuario() != null ? c.getUsuario().getId() : "-"),
                        c.getEndereco(),
                        c.getTipo().name(),
                        c.getApelido() != null ? c.getApelido() : "-"))
                .toList();
        console.imprimirTabela(List.of("ID", "Usuário", "Endereço", "Tipo", "Apelido"), linhas);
    }

    private void alterar() {
        Carteira carteira = selecionarCarteira("Selecione a carteira a alterar");
        if (carteira == null) {
            return;
        }
        console.getOut().println("O endereço é imutável: " + carteira.getEndereco());
        TipoCarteira tipo = selecionarTipo();
        String apelido = console.lerTextoOpcional("Novo apelido (Enter para deixar vazio):");
        Carteira alterada = carteiraService.alterar(carteira.getId(), tipo, apelido);
        console.getOut().println("Carteira " + alterada.getId() + " alterada com sucesso.");
    }

    private void remover() {
        Carteira carteira = selecionarCarteira("Selecione a carteira a remover");
        if (carteira == null) {
            return;
        }
        console.getOut().println("Dados da carteira:");
        console.getOut().println("  ID: " + carteira.getId());
        console.getOut().println("  Endereço: " + carteira.getEndereco());
        console.getOut().println("  Tipo: " + carteira.getTipo().name());
        console.getOut().println("  Apelido: " + (carteira.getApelido() != null ? carteira.getApelido() : "-"));

        VinculosCarteira vinculos = carteiraService.vinculos(carteira.getId());
        if (vinculos.snapshots() > 0 || vinculos.transacoes() > 0) {
            console.getOut().println("ATENÇÃO: a exclusão apagará em cascata:");
            console.getOut().println("  - " + vinculos.snapshots() + " snapshot(s) de saldo");
            console.getOut().println("  - " + vinculos.transacoes() + " registro(s) de transação");
        }

        if (console.confirmar("Confirma a exclusão da carteira")) {
            carteiraService.remover(carteira.getId());
            console.getOut().println("Carteira removida com sucesso.");
        } else {
            console.getOut().println("Exclusão cancelada.");
        }
    }

    private Usuario selecionarUsuario(String titulo) {
        List<Usuario> usuarios = usuarioService.listar();
        if (usuarios.isEmpty()) {
            console.getOut().println("Não há usuários cadastrados. Cadastre um usuário primeiro.");
            return null;
        }
        List<String> opcoes = usuarios.stream()
                .map(u -> u.getId() + " - " + u.getNome() + " (" + u.getEmail() + ")")
                .toList();
        int indice = console.escolherOpcao(titulo, opcoes);
        return usuarios.get(indice - 1);
    }

    private Carteira selecionarCarteira(String titulo) {
        List<Carteira> carteiras = carteiraService.listar();
        if (carteiras.isEmpty()) {
            console.getOut().println("Não há carteiras cadastradas.");
            return null;
        }
        List<String> opcoes = carteiras.stream()
                .map(c -> c.getId() + " - " + c.getEndereco() + " (" + c.getTipo().name() + ")")
                .toList();
        int indice = console.escolherOpcao(titulo, opcoes);
        return carteiras.get(indice - 1);
    }

    private TipoCarteira selecionarTipo() {
        int indice = console.escolherOpcao("Tipo da carteira", List.of("CRIADA", "IMPORTADA"));
        return TipoCarteira.values()[indice - 1];
    }
}
