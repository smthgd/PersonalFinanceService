package org.example.infrastructure;

import org.example.core.Wallet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletCsvTest {
    @TempDir
    Path directory;

    @Test
    void roundTripsQuotedNamesOperationsAndBudgets() throws Exception {
        var wallet = new Wallet(0, 0);
        String category = "Еда, \"вне дома\"";
        wallet.createIncomeCategory("Зарплата");
        wallet.createExpenseCategory(category);
        wallet.createExpenseCategory("Такси");
        wallet.setBudget(category, BigDecimal.ZERO);
        wallet.addIncome("Зарплата", BigDecimal.TEN);
        wallet.addExpense(category, new BigDecimal("3.50"));
        Path file = directory.resolve("wallet.csv");

        WalletCsv.exportTo(file, wallet);
        var imported = WalletCsv.importFrom(file);

        assertEquals(wallet.incomeCategoryNames(), imported.incomeCategoryNames());
        assertEquals(wallet.expenseCategoryNames(), imported.expenseCategoryNames());
        assertEquals(wallet.transactions(), imported.transactions());
        assertEquals(BigDecimal.ZERO, imported.budgetFor(category).orElseThrow());
        assertTrue(imported.budgetFor("Такси").isEmpty());
    }

    @Test
    void reportsRowWithUnknownCategory() throws Exception {
        Path file = directory.resolve("invalid.csv");
        Files.writeString(file, "type,category,amount\nEXPENSE_CATEGORY,Еда,10\nEXPENSE,Такси,2\n");

        var error = assertThrows(IOException.class, () -> WalletCsv.importFrom(file));

        assertTrue(error.getMessage().contains("Строка 3"));
        assertTrue(error.getMessage().contains("Такси"));
    }

    @Test
    void doesNotOverwriteExistingExportFile() throws Exception {
        Path file = directory.resolve("existing.csv");
        Files.writeString(file, "existing content");

        assertThrows(FileAlreadyExistsException.class, () -> WalletCsv.exportTo(file, new Wallet(0, 0)));
        assertEquals("existing content", Files.readString(file));
    }
}
