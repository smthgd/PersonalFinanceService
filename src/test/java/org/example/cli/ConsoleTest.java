package org.example.cli;

import org.example.core.AuthService;
import org.example.infrastructure.FileWalletStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleTest {
    @TempDir
    Path directory;

    @Test
    void offersHelpAndRejectsWalletCommandsBeforeLogin() {
        String output = run("help", "unknown", "report", "exit", "help");

        assertTrue(output.contains("Пример расхода:"));
        assertTrue(output.contains("Неизвестная команда. Введите help"));
        assertTrue(output.contains("Сначала войдите в учётную запись."));
        assertEquals(1, output.split("Пример расхода:", -1).length - 1);
    }

    @Test
    void writesTheSameTabularReportToTerminalAndFile() throws Exception {
        Path report = directory.resolve("report.txt");
        String output = run("register", "alice", "pw", "login", "alice", "pw",
                "expense-category", "Еда", "budget", "Еда", "30", "expense", "Еда", "35",
                "report", "report-file", report.toString(), "exit");

        String exported = Files.readString(report);
        assertTrue(output.contains(exported));
        assertTrue(exported.matches("(?s).*Еда\\s*\\|\\s*35\\s*\\|\\s*30\\s*\\|\\s*-5.*"));
        assertTrue(output.contains("бюджет категории «Еда» превышен на 5"));
    }

    @Test
    void warnsOnceAtBudgetThresholdAndReportsZeroBalance() {
        String output = run("register", "alice", "pw", "login", "alice", "pw",
                "income-category", "Работа", "income", "Работа", "90",
                "expense-category", "Еда", "budget", "Еда", "100",
                "expense", "Еда", "80", "expense", "Еда", "10", "exit");

        assertEquals(1, output.split("использовано не менее 80%", -1).length - 1);
        assertTrue(output.contains("баланс равен нулю"));
        assertFalse(output.contains("превышен на"));
    }

    private String run(String... lines) {
        var bytes = new ByteArrayOutputStream();
        var store = new FileWalletStore(directory.resolve("data"));
        try (var input = new Scanner(String.join("\n", lines));
             var output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            Console.run(input, output, new AuthService(store));
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
