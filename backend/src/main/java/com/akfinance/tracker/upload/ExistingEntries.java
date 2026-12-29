package com.akfinance.tracker.upload;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds entries that are already saved, so that the same payment is not added twice. */
@Repository
public class ExistingEntries {

    /** earned is true for income other than additional credits. */
    record Entry(boolean moneyIn, boolean earned, LocalDate date, String description, BigDecimal amount,
            String bankRef) {
    }

    private final JdbcClient jdbc;

    public ExistingEntries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Entry> between(long userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT false AS money_in, false AS earned, spent_on AS date, description, amount, bank_ref
                FROM expenses WHERE user_id = :userId AND spent_on BETWEEN :from AND :to
                UNION ALL
                SELECT true, kind = 'INCOME', received_on, description, amount, bank_ref
                FROM incomes WHERE user_id = :userId AND received_on BETWEEN :from AND :to
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(Entry.class)
                .list();
    }

    /** Each saved entry can match only one new one, so two equal payments on a day stay two. */
    static boolean removeMatch(List<Entry> saved, Entry entry) {
        for (Iterator<Entry> it = saved.iterator(); it.hasNext();) {
            if (isSame(it.next(), entry)) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    static boolean isSame(Entry saved, Entry entry) {
        if (saved.moneyIn() != entry.moneyIn()) {
            return false;
        }
        boolean sameAmount = saved.amount().compareTo(entry.amount()) == 0;
        if (saved.date().equals(entry.date()) && sameAmount) {
            return saved.bankRef() == null || entry.bankRef() == null || saved.bankRef().equals(entry.bankRef());
        }
        // A monthly salary is added on its usual day, which can differ from the day the bank shows
        return entry.earned() && saved.earned() && saved.bankRef() == null
                && saved.date().withDayOfMonth(1).equals(entry.date().withDayOfMonth(1))
                && (sameAmount || saved.description().equalsIgnoreCase(entry.description()));
    }
}
