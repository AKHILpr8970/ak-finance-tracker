package com.akfinance.tracker.upload;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the bank's "Particulars" into a short description and a suggested category.
 * UPI payments end in the shop's merchant category code, for example 5812 for a restaurant.
 */
record Particulars(String description, String category, boolean earned) {

    private static final int MAX_LENGTH = 200;
    /** Direction, number and other party. A picture reader often misreads the slashes. */
    private static final Pattern UPI = Pattern.compile(
            "UPI ?(?:OUT|IN)[/(?{|$]?[^/(?{|]*[/(?{|]+([^/]+).*");
    /** A first line that ends after the number, so the other party starts on the next line. */
    private static final Pattern NUMBER_LINE = Pattern.compile("^(UPI ?(?:OUT|IN)[/(?{|$]?[^/(?{|\\n]*)\\n[/(?{|]?");

    private static final Map<String, String> CATEGORIES = Map.ofEntries(
            Map.entry("5411", "Food"), Map.entry("5422", "Food"), Map.entry("5441", "Food"),
            Map.entry("5451", "Food"), Map.entry("5462", "Food"), Map.entry("5499", "Food"),
            Map.entry("5811", "Food"), Map.entry("5812", "Food"), Map.entry("5813", "Food"),
            Map.entry("5814", "Food"),
            Map.entry("4111", "Transport"), Map.entry("4112", "Transport"), Map.entry("4121", "Transport"),
            Map.entry("4131", "Transport"), Map.entry("4784", "Transport"), Map.entry("5541", "Transport"),
            Map.entry("5542", "Transport"), Map.entry("7523", "Transport"),
            Map.entry("6513", "Rent"),
            Map.entry("4814", "Bills"), Map.entry("4816", "Bills"), Map.entry("4899", "Bills"),
            Map.entry("4900", "Bills"), Map.entry("6300", "Bills"),
            Map.entry("5311", "Shopping"), Map.entry("5399", "Shopping"), Map.entry("5611", "Shopping"),
            Map.entry("5621", "Shopping"), Map.entry("5641", "Shopping"), Map.entry("5651", "Shopping"),
            Map.entry("5655", "Shopping"), Map.entry("5661", "Shopping"), Map.entry("5691", "Shopping"),
            Map.entry("5699", "Shopping"), Map.entry("5732", "Shopping"), Map.entry("5942", "Shopping"),
            Map.entry("5944", "Shopping"), Map.entry("5945", "Shopping"), Map.entry("5999", "Shopping"),
            Map.entry("5912", "Health"), Map.entry("8011", "Health"), Map.entry("8021", "Health"),
            Map.entry("8062", "Health"), Map.entry("8071", "Health"), Map.entry("8099", "Health"),
            Map.entry("5815", "Entertainment"), Map.entry("5816", "Entertainment"),
            Map.entry("7832", "Entertainment"), Map.entry("7841", "Entertainment"),
            Map.entry("7922", "Entertainment"), Map.entry("7941", "Entertainment"));

    static Particulars of(String text) {
        String line = text.replace('\n', ' ').replaceAll(" +", " ").strip();
        String upper = line.toUpperCase();

        if (upper.startsWith("UPI")) {
            // "UPIOUT/123456789012" on one line, then "/shop@bank/UPI/5812". Long names wrap anywhere.
            Matcher matcher = UPI.matcher(
                    NUMBER_LINE.matcher(text).replaceFirst("$1/").replace("\n", ""));
            String party = matcher.matches() ? matcher.group(1).strip() : "";
            boolean received = upper.replace(" ", "").startsWith("UPIIN");
            String description = (received ? "UPI from " : "UPI to ") + (party.isEmpty() ? line : party);
            return new Particulars(shorten(description), CATEGORIES.getOrDefault(lastCode(line), "Other"), false);
        }
        if (upper.startsWith("TO ATM")) {
            String place = afterSlash(line, 2).replaceFirst("^FBL- ?", "").replace('\\', ' ').replaceAll(" +", " ");
            return new Particulars(shorten("ATM withdrawal " + place), "ATM withdrawal", false);
        }
        if (upper.startsWith("POS/")) {
            String shop = afterSlash(line, 2).replaceFirst("\\\\.*", "").strip();
            return new Particulars(shorten("Card payment " + shop), "Other", false);
        }
        if (upper.startsWith("SBINT")) {
            return new Particulars("Savings interest", "Other", true);
        }
        return new Particulars(line.isEmpty() ? "No description" : shorten(line), "Other", upper.contains("SALARY"));
    }

    private static String afterSlash(String text, int count) {
        String[] parts = text.split("/", count + 1);
        return parts[parts.length - 1].strip();
    }

    private static String lastCode(String line) {
        String compact = line.replace(" ", "");
        String end = compact.substring(Math.max(0, compact.length() - 4));
        return end.replace('S', '5').replace('O', '0').replace('D', '0').replace('l', '1').replace('|', '1');
    }

    private static String shorten(String text) {
        String clean = text.strip();
        return clean.length() <= MAX_LENGTH ? clean : clean.substring(0, MAX_LENGTH);
    }
}
