package com.akfinance.tracker.income;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/** Income that is added again every month. nextOn is the next entry that has not been added yet. */
public record RepeatingIncome(long id, String description, BigDecimal amount, int dayOfMonth, LocalDate nextOn) {

    /** The same day one month later, or the last day of a shorter month. */
    public static LocalDate monthAfter(LocalDate date, int dayOfMonth) {
        YearMonth next = YearMonth.from(date).plusMonths(1);
        return next.atDay(Math.min(dayOfMonth, next.lengthOfMonth()));
    }
}
