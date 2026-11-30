package org.example.core;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletTest {
    private final Wallet wallet = new Wallet(0, 0);

    @Test
    void addsDecimalIncomeExactly() {
        wallet.createIncomeCategory("Зарплата");
        wallet.addIncome("Зарплата", new BigDecimal("0.10"));
        wallet.addIncome("Зарплата", new BigDecimal("0.20"));

        assertEquals(new BigDecimal("0.30"), wallet.totalIncome());
        assertEquals(2, wallet.transactions().size());
    }

    @Test
    void sumsSelectedCategoriesWithoutCountingDuplicates() {
        wallet.createExpenseCategory("Еда");
        wallet.createExpenseCategory("Такси");
        wallet.createExpenseCategory("Книги");
        wallet.addExpense("Еда", BigDecimal.TEN);
        wallet.addExpense("Такси", BigDecimal.ONE);
        wallet.addExpense("Книги", BigDecimal.TWO);

        assertEquals(new BigDecimal("11"), wallet.expensesByCategories(List.of("Еда", "Такси", " Еда ")));
    }

    @Test
    void identifiesMissingCategoryInSelection() {
        wallet.createIncomeCategory("Зарплата");

        var error = assertThrows(IllegalArgumentException.class,
                () -> wallet.incomeByCategories(List.of("Зарплата", "Премия")));

        assertTrue(error.getMessage().contains("Премия"));
    }

    @Test
    void rejectsInvalidAmountsWithoutRecordingOperations() {
        wallet.createExpenseCategory("Еда");

        assertThrows(IllegalArgumentException.class, () -> wallet.addExpense("Еда", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> wallet.setBudget("Еда", BigDecimal.ONE.negate()));
        assertTrue(wallet.transactions().isEmpty());
        assertTrue(wallet.budgetFor("Еда").isEmpty());
    }

    @Test
    void evaluatesExactBudgetWarningThresholdAndOverrun() {
        wallet.createExpenseCategory("Еда");
        wallet.setBudget("Еда", new BigDecimal("100"));
        wallet.addExpense("Еда", new BigDecimal("79.99"));
        assertFalse(wallet.hasReachedBudgetWarningThreshold("Еда"));

        wallet.addExpense("Еда", new BigDecimal("0.01"));
        assertTrue(wallet.hasReachedBudgetWarningThreshold("Еда"));
        assertEquals(0, wallet.budgetOverrun("Еда").signum());

        wallet.addExpense("Еда", new BigDecimal("20.20"));
        assertEquals(new BigDecimal("0.20"), wallet.budgetOverrun("Еда"));
    }

    @Test
    void renamesOnlyTransactionsOfTheSelectedCategoryType() {
        wallet.createIncomeCategory("Проезд");
        wallet.createExpenseCategory("Проезд");
        wallet.addIncome("Проезд", BigDecimal.TEN);
        wallet.addExpense("Проезд", BigDecimal.TWO);
        wallet.setBudget("Проезд", BigDecimal.TEN);

        wallet.renameExpenseCategory("Проезд", "Такси");

        assertEquals(List.of(
                new Transaction(Transaction.Type.INCOME, "Проезд", BigDecimal.TEN),
                new Transaction(Transaction.Type.EXPENSE, "Такси", BigDecimal.TWO)), wallet.transactions());
        assertEquals(BigDecimal.TEN, wallet.budgetFor("Такси").orElseThrow());
    }

    @Test
    void rejectsRenamingToAnExistingCategory() {
        wallet.createExpenseCategory("Еда");
        wallet.createExpenseCategory("Такси");

        assertThrows(IllegalArgumentException.class, () -> wallet.renameExpenseCategory("Еда", "Такси"));
        assertEquals(List.of("Еда", "Такси"), wallet.expenseCategoryNames());
    }

    @Test
    void deletesUnusedCategoriesAndProtectsRecordedOperations() {
        wallet.createExpenseCategory("Такси");
        wallet.setBudget("Такси", BigDecimal.TEN);
        wallet.createExpenseCategory("Еда");
        wallet.addExpense("Еда", BigDecimal.ONE);

        assertThrows(IllegalArgumentException.class, () -> wallet.deleteExpenseCategory("Еда"));
        wallet.deleteExpenseCategory("Такси");

        assertEquals(List.of("Еда"), wallet.expenseCategoryNames());
        assertEquals(1, wallet.transactions().size());
    }
}
