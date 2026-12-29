package com.akfinance.tracker.dashboard;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

/** A calendar period. Quarters and years start in January. */
public enum Period {
    DAY, MONTH, QUARTER, YEAR;

    public LocalDate firstDay(LocalDate date) {
        return switch (this) {
            case DAY -> date;
            case MONTH -> date.withDayOfMonth(1);
            case QUARTER -> LocalDate.of(date.getYear(), (date.getMonthValue() - 1) / 3 * 3 + 1, 1);
            case YEAR -> LocalDate.of(date.getYear(), 1, 1);
        };
    }

    public LocalDate lastDay(LocalDate date) {
        LocalDate first = firstDay(date);
        return switch (this) {
            case DAY -> first;
            case MONTH -> first.plusMonths(1).minusDays(1);
            case QUARTER -> first.plusMonths(3).minusDays(1);
            case YEAR -> first.plusYears(1).minusDays(1);
        };
    }

    /** Days and months are split into days, quarters and years into months. */
    public boolean isSplitIntoDays() {
        return this == DAY || this == MONTH;
    }

    /** The first day of every part of the period. */
    public List<LocalDate> parts(LocalDate date) {
        LocalDate last = lastDay(date);
        return Stream.iterate(firstDay(date), day -> !day.isAfter(last),
                day -> isSplitIntoDays() ? day.plusDays(1) : day.plusMonths(1)).toList();
    }
}
