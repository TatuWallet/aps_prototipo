package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.IntegridadeReferencialException;
import br.edu.ifpb.tatuwallet.exception.PersistenciaException;
import br.edu.ifpb.tatuwallet.exception.RegistroDuplicadoException;
import br.edu.ifpb.tatuwallet.exception.RegistroNaoEncontradoException;
import br.edu.ifpb.tatuwallet.exception.RpcException;
import br.edu.ifpb.tatuwallet.exception.SaldoInsuficienteException;
import br.edu.ifpb.tatuwallet.exception.ValidacaoException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Utilitário compartilhado pelos menus: tratamento centralizado de erros e leitura de opções.
 */
final class UiUtils {

    private UiUtils() {
    }

    /** Ação de menu que pode lançar qualquer exceção de serviço/persistência. */
    @FunctionalInterface
    interface Acao {
        void executar() throws Exception;
    }

    /**
     * Executa uma ação de menu capturando as exceções conhecidas e exibindo mensagem amigável
     * em português, sem stack trace, voltando ao menu.
     */
    static void executar(Console console, Acao acao) {
        try {
            acao.executar();
        } catch (SaldoInsuficienteException e) {
            if (e.getSaldoDisponivel() != null && e.getValorSolicitado() != null) {
                console.getOut().println("Saldo insuficiente: disponível "
                        + formatarEth(e.getSaldoDisponivel()) + " ETH, solicitado "
                        + formatarEth(e.getValorSolicitado()) + " ETH.");
            } else {
                console.getOut().println("Saldo insuficiente: " + e.getMessage());
            }
        } catch (AnvilIndisponivelException e) {
            console.getOut().println("Nó Anvil indisponível. Verifique se o container anvil está rodando e a variável ANVIL_URL.");
        } catch (RpcException e) {
            console.getOut().println("Erro JSON-RPC do nó Anvil: " + e.getMessage());
        } catch (RegistroNaoEncontradoException | RegistroDuplicadoException | ValidacaoException e) {
            console.getOut().println("Erro: " + e.getMessage());
        } catch (IntegridadeReferencialException e) {
            console.getOut().println("Erro de integridade referencial. " + e.getMessage());
        } catch (PersistenciaException e) {
            console.getOut().println("Erro de persistência no banco de dados. Verifique se o PostgreSQL está ativo e se o schema foi aplicado.");
        } catch (Exception e) {
            console.getOut().println("Erro inesperado: " + e.getMessage());
        }
    }

    /** Formata um valor ETH sem zeros à direita inúteis. */
    static String formatarEth(BigDecimal valor) {
        return valor == null ? "-" : valor.stripTrailingZeros().toPlainString();
    }

    /** Formata uma data/hora no padrão dd/MM/yyyy HH:mm. */
    static String formatarDataHora(LocalDateTime dataHora) {
        return dataHora == null ? "-" : dataHora.format(Console.FORMATO_DATA_HORA);
    }

    /** Abrevia um hash mantendo os 10 primeiros e os 6 últimos caracteres. */
    static String abreviarHash(String hash) {
        if (hash == null || hash.length() <= 16) {
            return hash;
        }
        return hash.substring(0, 10) + "..." + hash.substring(hash.length() - 6);
    }

    /**
     * Exibe um submenu com título e opções numeradas.
     * Devolve 0 para "Voltar" ou o número da opção escolhida (1..n).
     */
    static int lerOpcaoMenu(Console console, String titulo, List<String> opcoes) {
        console.getOut().println();
        console.getOut().println(titulo);
        for (int i = 0; i < opcoes.size(); i++) {
            console.getOut().println("  " + (i + 1) + ") " + opcoes.get(i));
        }
        console.getOut().println("  0) Voltar");
        while (true) {
            int opcao = console.lerInteiro("Opção:");
            if (opcao >= 0 && opcao <= opcoes.size()) {
                return opcao;
            }
            console.getOut().println("Opção inválida. Escolha entre 0 e " + opcoes.size() + ".");
        }
    }
}
