package br.edu.ifpb.tatuwallet.ui;

import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * Utilitário de entrada e saída de dados do console.
 *
 * <p>Nenhuma regra de negócio vive aqui: a classe apenas lê entradas, formata saídas e garante que
 * uma entrada inválida repita a pergunta em vez de derrubar o programa.</p>
 */
public class Console {

    /** Formato único de exibição e leitura de datas/horas na aplicação. */
    public static final DateTimeFormatter FORMATO_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Scanner scanner;
    private final PrintStream out;

    public Console(InputStream in, PrintStream out) {
        this.scanner = new Scanner(in);
        this.out = out;
    }

    public PrintStream getOut() {
        return out;
    }

    /**
     * Lê um texto não vazio, repetindo a pergunta enquanto a entrada for vazia.
     */
    public String lerTexto(String prompt) {
        while (true) {
            String linha = lerLinha(prompt);
            if (linha != null && !linha.isEmpty()) {
                return linha;
            }
            out.println("Entrada obrigatória. Tente novamente.");
        }
    }

    /**
     * Lê um texto opcional: um Enter vazio (ou o fim do stream) devolve {@code null}.
     */
    public String lerTextoOpcional(String prompt) {
        String linha = lerLinha(prompt);
        return (linha == null || linha.isEmpty()) ? null : linha;
    }

    /**
     * Lê um número inteiro, repetindo a pergunta enquanto a entrada for inválida.
     */
    public int lerInteiro(String prompt) {
        while (true) {
            String linha = lerLinha(prompt);
            if (linha != null) {
                try {
                    return Integer.parseInt(linha);
                } catch (NumberFormatException e) {
                    // cai no aviso abaixo
                }
            }
            out.println("Entrada inválida. Informe um número inteiro.");
        }
    }

    /**
     * Lê um número inteiro longo, repetindo a pergunta enquanto a entrada for inválida.
     */
    public long lerLong(String prompt) {
        while (true) {
            String linha = lerLinha(prompt);
            if (linha != null) {
                try {
                    return Long.parseLong(linha);
                } catch (NumberFormatException e) {
                    // cai no aviso abaixo
                }
            }
            out.println("Entrada inválida. Informe um número inteiro.");
        }
    }

    /**
     * Lê um decimal aceitando vírgula ou ponto como separador.
     */
    public BigDecimal lerDecimal(String prompt) {
        while (true) {
            BigDecimal valor = converterDecimal(lerLinha(prompt));
            if (valor != null) {
                return valor;
            }
            out.println("Entrada inválida. Informe um número decimal (ex.: 1.5 ou 1,5).");
        }
    }

    /**
     * Lê um decimal opcional aceitando vírgula ou ponto; Enter vazio devolve {@code null}.
     */
    public BigDecimal lerDecimalOpcional(String prompt) {
        while (true) {
            String linha = lerLinha(prompt);
            if (linha == null || linha.isEmpty()) {
                return null;
            }
            BigDecimal valor = converterDecimal(linha);
            if (valor != null) {
                return valor;
            }
            out.println("Entrada inválida. Informe um número decimal ou deixe em branco.");
        }
    }

    /**
     * Lê uma data/hora opcional no formato {@code dd/MM/yyyy HH:mm}; Enter vazio devolve {@code null}.
     *
     * <p>Uma data sem hora ({@code dd/MM/yyyy}) também é aceita e assume 00:00.</p>
     */
    public LocalDateTime lerDataHoraOpcional(String prompt) {
        while (true) {
            String linha = lerLinha(prompt);
            if (linha == null || linha.isEmpty()) {
                return null;
            }
            try {
                return LocalDateTime.parse(linha, FORMATO_DATA_HORA);
            } catch (DateTimeParseException e) {
                try {
                    return LocalDate.parse(linha, FORMATO_DATA).atStartOfDay();
                } catch (DateTimeParseException e2) {
                    out.println("Data/hora inválida. Use o formato dd/MM/yyyy HH:mm ou deixe em branco.");
                }
            }
        }
    }

    /**
     * Pergunta de confirmação s/n, aceitando maiúsculas e minúsculas.
     */
    public boolean confirmar(String prompt) {
        while (true) {
            String linha = lerLinha(prompt + " (s/n):");
            if (linha != null) {
                String resposta = linha.toLowerCase();
                if (resposta.equals("s") || resposta.equals("sim")) {
                    return true;
                }
                if (resposta.equals("n") || resposta.equals("nao") || resposta.equals("não")) {
                    return false;
                }
            }
            out.println("Resposta inválida. Informe 's' ou 'n'.");
        }
    }

    /**
     * Exibe as opções numeradas e devolve o índice (base 1) escolhido.
     */
    public int escolherOpcao(String titulo, List<String> opcoes) {
        if (titulo != null && !titulo.isBlank()) {
            out.println();
            out.println(titulo);
        }
        for (int i = 0; i < opcoes.size(); i++) {
            out.println("  " + (i + 1) + ") " + opcoes.get(i));
        }
        while (true) {
            int escolha = lerInteiro("Opção:");
            if (escolha >= 1 && escolha <= opcoes.size()) {
                return escolha;
            }
            out.println("Opção inválida. Escolha entre 1 e " + opcoes.size() + ".");
        }
    }

    /**
     * Imprime uma tabela alinhada. Uma lista vazia gera mensagem informativa.
     */
    public void imprimirTabela(List<String> cabecalhos, List<List<String>> linhas) {
        if (linhas == null || linhas.isEmpty()) {
            out.println("Nenhum registro encontrado.");
            return;
        }

        int colunas = cabecalhos.size();
        int[] larguras = new int[colunas];
        for (int i = 0; i < colunas; i++) {
            larguras[i] = cabecalhos.get(i) == null ? 0 : cabecalhos.get(i).length();
        }
        for (List<String> linha : linhas) {
            for (int i = 0; i < colunas; i++) {
                larguras[i] = Math.max(larguras[i], celula(linha, i).length());
            }
        }

        out.println(formatarLinha(cabecalhos, larguras));
        out.println(formatarSeparador(larguras));
        for (List<String> linha : linhas) {
            out.println(formatarLinha(linha, larguras));
        }
    }

    private String formatarLinha(List<String> valores, int[] larguras) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < larguras.length; i++) {
            if (i > 0) {
                sb.append(" | ");
            }
            String valor = celula(valores, i);
            sb.append(valor);
            sb.append(" ".repeat(larguras[i] - valor.length()));
        }
        return sb.toString();
    }

    private String formatarSeparador(int[] larguras) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < larguras.length; i++) {
            if (i > 0) {
                sb.append("-+-");
            }
            sb.append("-".repeat(larguras[i]));
        }
        return sb.toString();
    }

    private String celula(List<String> linha, int indice) {
        if (linha == null || indice >= linha.size() || linha.get(indice) == null) {
            return "";
        }
        return linha.get(indice);
    }

    private BigDecimal converterDecimal(String texto) {
        if (texto == null || texto.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Lê e normaliza uma linha já sem espaços nas pontas; devolve {@code null} no fim do stream.
     */
    private String lerLinha(String prompt) {
        out.print(prompt);
        out.print(" ");
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine().trim();
    }
}
