package com.akfinance.tracker.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every query is limited to one user's own records. */
@Repository
public class DashboardRepository {

    public record CategoryTotal(String name, BigDecimal amount) {
    }

    private record PartTotal(LocalDate start, BigDecimal amount) {
    }

    private final JdbcClient jdbc;

    public DashboardRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Totals by the first day of each day or month. Parts with nothing in them are left out. */
    public Map<LocalDate, BigDecimal> expensesByPart(long userId, LocalDate from, LocalDate to, boolean byDay) {
        return byPart("""
                SELECT CAST(date_trunc(:unit, CAST(spent_on AS TIMESTAMP)) AS DATE) AS start, sum(amount) AS amount
                FROM expenses
                WHERE user_id = :userId AND spent_on BETWEEN :from AND :to
                GROUP BY 1
                """, userId, from, to, byDay);
    }

    /** Leaves out additional credits. */
    public Map<LocalDate, BigDecimal> incomeByPart(long userId, LocalDate from, LocalDate to, boolean byDay) {
        return byPart("""
                SELECT CAST(date_trunc(:unit, CAST(received_on AS TIMESTAMP)) AS DATE) AS start, sum(amount) AS amount
                FROM incomes
                WHERE user_id = :userId AND kind = 'INCOME' AND received_on BETWEEN :from AND :to
                GROUP BY 1
                """, userId, from, to, byDay);
    }

    /** Money received from other people. */
    public Map<LocalDate, BigDecimal> creditsByPart(long userId, LocalDate from, LocalDate to, boolean byDay) {
        return byPart("""
                SELECT CAST(date_trunc(:unit, CAST(received_on AS TIMESTAMP)) AS DATE) AS start, sum(amount) AS amount
                FROM incomes
                WHERE user_id = :userId AND kind = 'CREDIT' AND received_on BETWEEN :from AND :to
                GROUP BY 1
                """, userId, from, to, byDay);
    }

    private Map<LocalDate, BigDecimal> byPart(String sql, long userId, LocalDate from, LocalDate to, boolean byDay) {
        Map<LocalDate, BigDecimal> totals = new HashMap<>();
        jdbc.sql(sql)
                .param("unit", byDay ? "day" : "month")
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(PartTotal.class)
                .list()
                .forEach(part -> totals.put(part.start(), part.amount()));
        return totals;
    }

    public List<CategoryTotal> expensesByCategory(long userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT c.name, sum(e.amount) AS amount
                FROM expenses e
                JOIN categories c ON c.id = e.category_id
                WHERE e.user_id = :userId AND e.spent_on BETWEEN :from AND :to
                GROUP BY c.id, c.name
                ORDER BY amount DESC, lower(c.name)
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(CategoryTotal.class)
                .list();
    }
}
