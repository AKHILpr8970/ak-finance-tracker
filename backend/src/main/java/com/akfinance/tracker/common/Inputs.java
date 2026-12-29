package com.akfinance.tracker.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Checks shared by everything the user can type in. */
public final class Inputs {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");
    private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

    private Inputs() {
    }

    public static String text(String value, int maxLength, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            throw badRequest("Enter a " + label + ".");
        }
        if (text.length() > maxLength) {
            throw badRequest("Use at most " + maxLength + " characters for the " + label + ".");
        }
        return text;
    }

    public static BigDecimal amount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw badRequest("Enter an amount above zero.");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw badRequest("That amount is too large.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw badRequest("Use at most two decimal places for the amount.");
        }
        return amount;
    }

    public static LocalDate pastOrToday(LocalDate date) {
        if (date == null) {
            throw badRequest("Enter a date.");
        }
        if (date.isAfter(LocalDate.now())) {
            throw badRequest("The date cannot be in the future.");
        }
        if (date.isBefore(EARLIEST)) {
            throw badRequest("The date cannot be before the year 2000.");
        }
        return date;
    }

    public static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    /** Also used for another user's records, so nobody can tell whether they exist. */
    public static void requireFound(int changedRows) {
        if (changedRows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "That entry no longer exists.");
        }
    }
}
