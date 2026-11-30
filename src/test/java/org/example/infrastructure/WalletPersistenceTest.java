package org.example.infrastructure;

import org.example.core.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletPersistenceTest {
    @TempDir
    Path directory;

    @Test
    void restoresIdentityOperationsAndBudgetAfterRestart() throws Exception {
        var store = new FileWalletStore(directory);
        var auth = new AuthService(store);
        char[] password = "alice-password".toCharArray();
        auth.register("alice", password);
        var alice = auth.login("alice", password).orElseThrow();
        alice.wallet().createExpenseCategory("Еда");
        alice.wallet().setBudget("Еда", BigDecimal.TEN);
        alice.wallet().addExpense("Еда", new BigDecimal("12.50"));
        auth.saveWallets();

        var restored = new AuthService(store).login("alice", password).orElseThrow();

        assertEquals(alice.uuid(), restored.uuid());
        assertEquals(alice.wallet().transactions(), restored.wallet().transactions());
        assertEquals(BigDecimal.TEN, restored.wallet().budgetFor("Еда").orElseThrow());
        assertEquals(new BigDecimal("2.50"), restored.wallet().budgetOverrun("Еда"));
    }

    @Test
    void checksPasswordsAndKeepsAccountsSeparate() throws Exception {
        var store = new FileWalletStore(directory);
        var auth = new AuthService(store);
        char[] alicePassword = "alice-password".toCharArray();
        char[] bobPassword = "bob-password".toCharArray();
        auth.register("alice", alicePassword);
        auth.register("bob", bobPassword);
        auth.login("alice", alicePassword).orElseThrow().wallet().createIncomeCategory("Зарплата");
        auth.saveWallets();

        var restored = new AuthService(store);
        assertTrue(restored.login("alice", bobPassword).isEmpty());
        assertTrue(restored.login("bob", bobPassword).orElseThrow().wallet().isEmpty());
        assertEquals(List.of("Зарплата"),
                restored.login("alice", alicePassword).orElseThrow().wallet().incomeCategoryNames());
        assertThrows(IllegalArgumentException.class, () -> restored.register("alice", bobPassword));
    }

    @Test
    void rejectsTruncatedWalletAndLeavesFileIntact() throws Exception {
        var store = new FileWalletStore(directory);
        var auth = new AuthService(store);
        char[] password = "alice-password".toCharArray();
        auth.register("alice", password);
        auth.saveWallets();

        Path file;
        try (var files = Files.list(directory)) {
            file = files.findFirst().orElseThrow();
        }
        var lines = Files.readAllLines(file);
        var truncated = lines.subList(0, lines.size() - 1);
        Files.write(file, truncated);

        var restored = new AuthService(store);
        assertThrows(UncheckedIOException.class, () -> restored.login("alice", password));
        restored.saveWallets();
        assertEquals(truncated, Files.readAllLines(file));
    }
}
