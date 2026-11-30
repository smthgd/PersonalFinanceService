package org.example.cli;

import org.example.core.Wallet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class WalletReport {
    private WalletReport() {
    }

    static String format(Wallet wallet) {
        StringBuilder report = new StringBuilder();
        report.append("Общий доход: ").append(wallet.totalIncome().toPlainString()).append('\n');
        report.append("Доходы по категориям:\n");
        List<List<String>> incomeRows = new ArrayList<>();
        for (String category : wallet.incomeCategoryNames()) {
            BigDecimal income = wallet.incomeByCategories(List.of(category));
            incomeRows.add(List.of(category, income.toPlainString()));
        }
        appendTable(report, List.of("Категория", "Доход"), incomeRows);

        report.append("\nОбщие расходы: ").append(wallet.totalExpenses().toPlainString()).append('\n');
        report.append("Расходы и бюджеты по категориям:\n");
        List<List<String>> expenseRows = new ArrayList<>();
        for (String category : wallet.expenseCategoryNames()) {
            BigDecimal spent = wallet.expensesByCategories(List.of(category));
            var budget = wallet.budgetFor(category);
            expenseRows.add(List.of(category, spent.toPlainString(),
                    budget.map(BigDecimal::toPlainString).orElse("Не задан"),
                    budget.map(limit -> limit.subtract(spent).toPlainString()).orElse("—")));
        }
        appendTable(report, List.of("Категория", "Расход", "Бюджет", "Остаток"), expenseRows);
        return report.toString();
    }

    private static void appendTable(StringBuilder output, List<String> headings, List<List<String>> rows) {
        if (rows.isEmpty()) {
            output.append("Категорий пока нет.\n");
            return;
        }

        int[] widths = headings.stream().mapToInt(String::length).toArray();
        for (List<String> row : rows) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], row.get(i).length());
            }
        }
        appendRow(output, headings, widths);
        for (int i = 0; i < widths.length; i++) {
            output.append(i == 0 ? "" : "-+-").append("-".repeat(widths[i]));
        }
        output.append('\n');
        for (List<String> row : rows) {
            appendRow(output, row, widths);
        }
    }

    private static void appendRow(StringBuilder output, List<String> cells, int[] widths) {
        output.append(cells.getFirst()).append(" ".repeat(widths[0] - cells.getFirst().length()));
        for (int i = 1; i < widths.length; i++) {
            String cell = cells.get(i);
            output.append(" | ").append(" ".repeat(widths[i] - cell.length())).append(cell);
        }
        output.append('\n');
    }
}
