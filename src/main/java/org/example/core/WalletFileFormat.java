package org.example.core;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.EOFException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.UUID;

final class WalletFileFormat {
    private static final String VERSION = "personal-finance-v1";

    private WalletFileFormat() {
    }

    static User readCredentials(String login, BufferedReader input) throws IOException {
        if (!VERSION.equals(input.readLine()) || !login.equals(input.readLine())) {
            throw new IOException("Неизвестный формат файла или неверный логин.");
        }
        UUID uuid = UUID.fromString(requireLine(input));
        byte[] salt = Base64.getDecoder().decode(requireLine(input));
        byte[] hash = Base64.getDecoder().decode(requireLine(input));
        if (salt.length != User.SALT_BYTES || hash.length != User.HASH_BYTES) {
            throw new IOException("Повреждены учётные данные.");
        }
        return new User(uuid, login, salt, hash);
    }

    static Wallet readWallet(BufferedReader input) throws IOException {
        Wallet wallet = new Wallet(0, 0);
        for (int count = readCount(input); count > 0; count--) {
            wallet.createIncomeCategory(requireLine(input));
        }
        for (int count = readCount(input); count > 0; count--) {
            String category = requireLine(input);
            wallet.createExpenseCategory(category);
            String budget = requireLine(input);
            if (!budget.isEmpty()) {
                wallet.setBudget(category, new BigDecimal(budget));
            }
        }
        for (int count = readCount(input); count > 0; count--) {
            Transaction.Type type = Transaction.Type.valueOf(requireLine(input));
            String category = requireLine(input);
            BigDecimal amount = new BigDecimal(requireLine(input));
            switch (type) {
                case INCOME -> wallet.addIncome(category, amount);
                case EXPENSE -> wallet.addExpense(category, amount);
            }
        }
        if (input.readLine() != null) {
            throw new IOException("Обнаружены лишние данные в файле кошелька.");
        }
        return wallet;
    }

    static void write(User user, BufferedWriter output) throws IOException {
        writeLine(output, VERSION);
        writeLine(output, user.login());
        writeLine(output, user.uuid().toString());
        writeLine(output, Base64.getEncoder().encodeToString(user.salt()));
        writeLine(output, Base64.getEncoder().encodeToString(user.passwordHash()));

        Wallet wallet = user.wallet();
        var incomeCategories = wallet.incomeCategoryNames();
        writeLine(output, Integer.toString(incomeCategories.size()));
        for (String category : incomeCategories) {
            writeLine(output, category);
        }

        var expenseCategories = wallet.expenseCategoryNames();
        writeLine(output, Integer.toString(expenseCategories.size()));
        for (String category : expenseCategories) {
            writeLine(output, category);
            writeLine(output, wallet.budgetFor(category).map(BigDecimal::toPlainString).orElse(""));
        }

        var transactions = wallet.transactions();
        writeLine(output, Integer.toString(transactions.size()));
        for (Transaction transaction : transactions) {
            writeLine(output, transaction.type().name());
            writeLine(output, transaction.category());
            writeLine(output, transaction.amount().toPlainString());
        }
    }

    private static void writeLine(BufferedWriter output, String value) throws IOException {
        output.write(value);
        output.newLine();
    }

    private static String requireLine(BufferedReader input) throws IOException {
        String line = input.readLine();
        if (line == null) {
            throw new EOFException("Файл кошелька обрывается.");
        }
        return line;
    }

    private static int readCount(BufferedReader input) throws IOException {
        int count = Integer.parseInt(requireLine(input));
        if (count < 0) {
            throw new IOException("Отрицательное число записей в файле кошелька.");
        }
        return count;
    }
}
