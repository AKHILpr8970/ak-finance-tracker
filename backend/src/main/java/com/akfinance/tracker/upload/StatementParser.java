package com.akfinance.tracker.upload;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns table text into transactions. Every amount is checked against the running balance:
 * the balance before, plus or minus the amount, must give the balance after.
 */
final class StatementParser {

    private static final List<String> MONTHS = List.of(
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC");
    private static final Pattern DATE = Pattern.compile("(\\d{2})-?([A-Z]{3})-?(\\d{4})");

    /**
     * date and amount are null when they could not be read. checkDate and checkAmount are true
     * when the value may be wrong and the user should compare it with the statement.
     */
    record Transaction(LocalDate date, String particulars, String tranId, BigDecimal amount,
            boolean moneyIn, boolean checkDate, boolean checkAmount) {
    }

    private StatementParser() {
    }

    /** exact is true for text taken from a PDF, and false for text read from a picture. */
    static List<Transaction> parse(List<RawRow> rows, boolean exact) {
        BigDecimal opening = null;
        List<RawRow> transactions = new ArrayList<>();
        for (RawRow row : rows) {
            boolean out = !row.withdrawal().isBlank();
            boolean in = !row.deposit().isBlank();
            boolean hasBalance = !row.balance().isBlank();
            boolean header = out && in && date(row.date()) == null && date(row.valueDate()) == null;
            // The opening balance has no amount, and the grand total has no balance
            if (hasBalance && (out || in) && !header) {
                transactions.add(row);
            } else if (hasBalance && !header && transactions.isEmpty()) {
                opening = balance(row);
            }
        }

        LocalDate[] dates = new LocalDate[transactions.size()];
        boolean[] checkDate = new boolean[dates.length];
        readDates(transactions, exact, dates, checkDate);

        BigDecimal[] changes = new BigDecimal[dates.length];
        boolean[] checkAmount = new boolean[dates.length];
        readAmounts(transactions, opening, changes, checkAmount);

        List<Transaction> result = new ArrayList<>();
        for (int i = 0; i < dates.length; i++) {
            RawRow row = transactions.get(i);
            result.add(new Transaction(dates[i], row.particulars(), row.tranId(),
                    changes[i] == null ? null : changes[i].abs(), isMoneyIn(row), checkDate[i], checkAmount[i]));
        }
        return result;
    }

    private static boolean isMoneyIn(RawRow row) {
        // A smudge can look like text, so if both cells have something, the one with an amount counts
        return row.withdrawal().isBlank() || money(row.withdrawal()) == null && money(row.deposit()) != null;
    }

    // Dates

    private static void readDates(List<RawRow> rows, boolean exact, LocalDate[] dates, boolean[] check) {
        for (int i = 0; i < dates.length; i++) {
            LocalDate date = date(rows.get(i).date());
            LocalDate valueDate = date(rows.get(i).valueDate());
            dates[i] = date != null ? date : valueDate;
            // The two dates are nearly always the same, so a difference may be a reading mistake
            check[i] = dates[i] == null || !exact && !dates[i].equals(valueDate) || !exact && date == null;
        }
        if (exact) {
            return;
        }
        // The rows are in date order, so a date between two sure ones must fit between them
        for (int i = 0; i < dates.length; i++) {
            LocalDate before = nearestSure(dates, check, i, -1);
            LocalDate after = nearestSure(dates, check, i, 1);
            if (check[i]) {
                if (before != null && before.equals(after)) {
                    dates[i] = before;
                    check[i] = false;
                }
            } else if (before != null && dates[i].isBefore(before) || after != null && dates[i].isAfter(after)) {
                check[i] = true;
            }
        }
    }

    private static LocalDate nearestSure(LocalDate[] dates, boolean[] check, int from, int step) {
        for (int i = from + step; i >= 0 && i < dates.length; i += step) {
            if (!check[i]) {
                return dates[i];
            }
        }
        return null;
    }

    static LocalDate date(String text) {
        String clean = text.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9-]", "");
        int dash = clean.indexOf('-');
        if (dash > 0) {
            // Letters that a picture reader confuses with digits, only in the day
            String day = clean.substring(0, dash).replace('O', '0').replace('L', '1').replace('I', '1');
            clean = day + clean.substring(dash);
        }
        Matcher matcher = DATE.matcher(clean);
        if (!matcher.matches() || !MONTHS.contains(matcher.group(2))) {
            return null;
        }
        try {
            return LocalDate.of(Integer.parseInt(matcher.group(3)), MONTHS.indexOf(matcher.group(2)) + 1,
                    Integer.parseInt(matcher.group(1)));
        } catch (DateTimeException ex) {
            return null;
        }
    }

    // Amounts

    /** Money in is positive and money out is negative. */
    private static BigDecimal change(RawRow row) {
        if (isMoneyIn(row)) {
            return money(row.deposit());
        }
        BigDecimal withdrawal = money(row.withdrawal());
        return withdrawal == null ? null : withdrawal.negate();
    }

    private static BigDecimal balance(RawRow row) {
        BigDecimal balance = money(row.balance());
        return balance != null && row.drCr().strip().equalsIgnoreCase("DR") ? balance.negate() : balance;
    }

    /** The bank always prints two decimals, so a missing point can be put back. */
    static BigDecimal money(String text) {
        String clean = text.replaceAll("[^0-9.]", "");
        if (clean.matches("\\d+\\.\\d{2}")) {
            return new BigDecimal(clean);
        }
        String digits = clean.replace(".", "");
        return digits.length() < 3 || digits.length() > 12 ? null : new BigDecimal(digits).movePointLeft(2);
    }

    private static void readAmounts(List<RawRow> rows, BigDecimal opening, BigDecimal[] changes, boolean[] check) {
        int count = changes.length;
        BigDecimal[] balances = new BigDecimal[count];
        for (int i = 0; i < count; i++) {
            changes[i] = change(rows.get(i));
            balances[i] = balance(rows.get(i));
        }

        BigDecimal before = opening;
        // Whether the balance before this row has itself been confirmed
        boolean sure = opening != null;
        for (int i = 0; i < count; i++) {
            BigDecimal expected = add(before, changes[i]);
            boolean nextConfirmsBalance = i + 1 < count
                    && equal(add(balances[i], changes[i + 1]), balances[i + 1]);
            if (equal(expected, balances[i])) {
                before = balances[i];
                sure = true;
            } else if (i + 1 < count && equal(add(expected, changes[i + 1]), balances[i + 1])) {
                // Only the balance of this row was misread
                before = expected;
                sure = true;
            } else if (sure && nextConfirmsBalance && isMisread(rows.get(i), changes[i], balances[i].subtract(before))) {
                // Offer the amount that fits the balance, but ask the user to compare it
                changes[i] = balances[i].subtract(before);
                check[i] = true;
                before = balances[i];
            } else {
                check[i] = true;
                before = balances[i];
                sure = nextConfirmsBalance;
            }
        }
    }

    /**
     * Whether the amount worked out from the balance is what the picture shows, give or take a
     * misread digit. A bigger difference means that something else is wrong, such as a missing row.
     */
    private static boolean isMisread(RawRow row, BigDecimal read, BigDecimal workedOut) {
        if (workedOut.signum() == 0 || workedOut.signum() > 0 != isMoneyIn(row)) {
            return false;
        }
        String shown = (isMoneyIn(row) ? row.deposit() : row.withdrawal()).replaceAll("\\D", "");
        String expected = workedOut.abs().movePointRight(2).toBigInteger().toString();
        return read == null || distance(shown, expected) <= Math.max(1, expected.length() / 3);
    }

    /** How many digits must be added, removed or changed to turn one text into the other. */
    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            row[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                diagonal = row[j];
                row[j] = Math.min(cost, Math.min(row[j], row[j - 1]) + 1);
            }
        }
        return row[b.length()];
    }

    private static BigDecimal add(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.add(b);
    }

    private static boolean equal(BigDecimal a, BigDecimal b) {
        return a != null && b != null && a.compareTo(b) == 0;
    }
}
