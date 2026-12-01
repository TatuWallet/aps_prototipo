package br.edu.ifpb.tatuwallet.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleTest {

    private Console criarConsole(String entradas) {
        InputStream in = new ByteArrayInputStream(entradas.getBytes(StandardCharsets.UTF_8));
        PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        return new Console(in, out);
    }

    @Test
    void deveLerDecimalComVirgulaEPonto() {
        Console console = criarConsole("1,5\n2.75\n");
        assertEquals(new BigDecimal("1.5"), console.lerDecimal("Valor:"));
        assertEquals(new BigDecimal("2.75"), console.lerDecimal("Valor:"));
    }

    @Test
    void deveRepetirLerInteiroAposEntradaInvalida() {
        Console console = criarConsole("abc\n42\n");
        assertEquals(42, console.lerInteiro("Número:"));
    }

    @Test
    void deveConfirmarComSENinaN() {
        assertTrue(criarConsole("s\n").confirmar("Confirma"));
        assertTrue(criarConsole("S\n").confirmar("Confirma"));
        assertFalse(criarConsole("n\n").confirmar("Confirma"));
        assertFalse(criarConsole("N\n").confirmar("Confirma"));
    }

    @Test
    void deveLerDataHoraOpcionalComEnterVazio() {
        Console console = criarConsole("\n");
        assertNull(console.lerDataHoraOpcional("Data:"));
    }

    @Test
    void deveLerDataHoraOpcionalValida() {
        Console console = criarConsole("31/12/2025 23:59\n");
        assertEquals(LocalDateTime.of(2025, 12, 31, 23, 59), console.lerDataHoraOpcional("Data:"));
    }

    @Test
    void deveRepetirDataHoraOpcionalInvalida() {
        Console console = criarConsole("32/13/2025 99:99\n01/01/2026 10:30\n");
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 30), console.lerDataHoraOpcional("Data:"));
    }
}
