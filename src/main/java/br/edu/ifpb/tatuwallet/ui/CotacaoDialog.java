package br.edu.ifpb.tatuwallet.ui;

import br.edu.ifpb.tatuwallet.model.Criptomoeda;
import br.edu.ifpb.tatuwallet.model.PrecoHistorico;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.converter.LocalDateStringConverter;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.function.Consumer;

final class CotacaoDialog {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter HORA = new DateTimeFormatterBuilder()
            .appendPattern("HH:mm")
            .optionalStart().appendPattern(":ss")
            .appendFraction(ChronoField.NANO_OF_SECOND, 0, 6, true).optionalEnd()
            .toFormatter().withResolverStyle(ResolverStyle.STRICT);

    private CotacaoDialog() { }

    static void abrir(Window dono, ContextoAplicacao contexto, Criptomoeda moeda,
                      PrecoHistorico existente, Consumer<PrecoHistorico> sucesso) {
        boolean edicao = existente != null;
        LocalDateTime dataHora = edicao ? existente.getDataHora() : LocalDateTime.now().withNano(0);
        DatePicker data = campoData("Data da cotação");
        data.setValue(dataHora.toLocalDate());
        data.setId("cotacao-data");
        data.setMaxWidth(Double.MAX_VALUE);
        TextField hora = new TextField(dataHora.toLocalTime().toString());
        hora.setId("cotacao-hora");
        hora.setPromptText("HH:mm ou HH:mm:ss");
        TextField preco = new TextField(edicao ? existente.getPreco().toPlainString().replace('.', ',') : "");
        preco.setId("cotacao-preco");
        preco.setPromptText("Ex.: 1234,56789012");
        VBox campoData = MoedasUi.campo("Data", data);
        VBox campoHora = MoedasUi.campo("Hora", hora);
        HBox.setHgrow(campoData, Priority.ALWAYS);
        HBox.setHgrow(campoHora, Priority.ALWAYS);
        VBox campos = new VBox(12, MoedasUi.campo("Valor em BRL", preco), new HBox(10, campoData, campoHora),
                Modal.rotulo("Use até oito casas decimais no valor.", "texto-mudo"));

        Modal.formulario(dono, edicao ? "Editar cotação" : "Registrar cotação", moeda.getSimbolo(),
                campos, edicao ? "Salvar alterações" : "Registrar", false, null, resposta -> {
                    BigDecimal valor;
                    LocalDateTime dataEfetiva;
                    try {
                        valor = lerPreco(preco.getText());
                        LocalDate dia = data.getConverter().fromString(data.getEditor().getText());
                        dataEfetiva = lerDataHora(dia, hora.getText());
                    } catch (DateTimeException erro) {
                        resposta.falhar("Informe uma data válida para a cotação.");
                        return;
                    } catch (IllegalArgumentException erro) {
                        resposta.falhar(erro.getMessage());
                        return;
                    }
                    MoedasUi.executar(() -> edicao
                                    ? contexto.getCotacaoService().alterar(existente.getId(), valor, dataEfetiva)
                                    : contexto.getCotacaoService().inserir(moeda.getId(), valor, dataEfetiva),
                            cotacao -> {
                                resposta.concluir();
                                sucesso.accept(cotacao);
                            }, erro -> resposta.falhar(MoedasUi.mensagem(erro,
                                    "Não foi possível salvar a cotação no PostgreSQL.")));
                });
    }

    static BigDecimal lerPreco(String texto) {
        BigDecimal valor;
        try {
            valor = new BigDecimal(texto.strip().replace(',', '.'));
        } catch (NumberFormatException erro) {
            throw new IllegalArgumentException("Informe um valor decimal válido.");
        }
        if (valor.signum() < 0) throw new IllegalArgumentException("O valor não pode ser negativo.");
        BigDecimal normalizado = valor.stripTrailingZeros();
        if (normalizado.scale() > 8 || (long) normalizado.precision() - normalizado.scale() > 12) {
            throw new IllegalArgumentException("Use até doze dígitos inteiros e oito casas decimais.");
        }
        return valor;
    }

    static DatePicker campoData(String nome) {
        DatePicker data = new DatePicker();
        data.setConverter(new LocalDateStringConverter(DIA, DIA));
        data.setPromptText("dd/mm/aaaa");
        data.setAccessibleText(nome);
        return data;
    }

    static LocalDateTime lerDataHora(LocalDate data, String hora) {
        if (data == null) throw new IllegalArgumentException("Informe a data da cotação.");
        try {
            return LocalDateTime.of(data, LocalTime.parse(hora.strip(), HORA));
        } catch (DateTimeException erro) {
            throw new IllegalArgumentException("Informe uma hora válida no formato HH:mm ou HH:mm:ss.");
        }
    }
}
