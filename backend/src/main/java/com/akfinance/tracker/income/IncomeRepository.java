package com.akfinance.tracker.income;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every query is limited to one user's own income. */
@Repository
public class IncomeRepository {

    private final JdbcClient jdbc;

    public IncomeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Filters that are null are not used. */
    public List<Income> find(long userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT id, received_on, description, amount, kind
                FROM incomes
                WHERE user_id = :userId
                  AND (CAST(:from AS DATE) IS NULL OR received_on >= CAST(:from AS DATE))
                  AND (CAST(:to AS DATE) IS NULL OR received_on <= CAST(:to AS DATE))
                ORDER BY received_on DESC, id DESC
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(Income.class)
                .list();
    }

    public void insert(long userId, LocalDate receivedOn, String description, BigDecimal amount,
            IncomeKind kind, String bankRef) {
        jdbc.sql("""
                INSERT INTO incomes (user_id, received_on, description, amount, kind, bank_ref)
                VALUES (:userId, :receivedOn, :description, :amount, :kind, :bankRef)
                """)
                .param("userId", userId)
                .param("receivedOn", receivedOn)
                .param("description", description)
                .param("amount", amount)
                .param("kind", kind.name())
                .param("bankRef", bankRef)
                .update();
    }

    public int update(long userId, long id, LocalDate receivedOn, String description, BigDecimal amount,
            IncomeKind kind) {
        return jdbc.sql("""
                UPDATE incomes SET received_on = :receivedOn, description = :description,
                    amount = :amount, kind = :kind
                WHERE id = :id AND user_id = :userId
                """)
                .param("kind", kind.name())
                .param("receivedOn", receivedOn)
                .param("description", description)
                .param("amount", amount)
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    public int delete(long userId, long id) {
        return jdbc.sql("DELETE FROM incomes WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    public List<RepeatingIncome> findRepeating(long userId) {
        return jdbc.sql("""
                SELECT id, description, amount, day_of_month, next_on
                FROM repeating_incomes WHERE user_id = :userId ORDER BY lower(description), id
                """)
                .param("userId", userId)
                .query(RepeatingIncome.class)
                .list();
    }

    /** Locks the rows, so two requests at the same moment cannot add the same month twice. */
    public List<RepeatingIncome> lockDue(long userId, LocalDate today) {
        return jdbc.sql("""
                SELECT id, description, amount, day_of_month, next_on
                FROM repeating_incomes WHERE user_id = :userId AND next_on <= :today
                ORDER BY id FOR UPDATE
                """)
                .param("userId", userId)
                .param("today", today)
                .query(RepeatingIncome.class)
                .list();
    }

    public void insertRepeating(long userId, String description, BigDecimal amount, int dayOfMonth, LocalDate nextOn) {
        jdbc.sql("""
                INSERT INTO repeating_incomes (user_id, description, amount, day_of_month, next_on)
                VALUES (:userId, :description, :amount, :dayOfMonth, :nextOn)
                """)
                .param("userId", userId)
                .param("description", description)
                .param("amount", amount)
                .param("dayOfMonth", dayOfMonth)
                .param("nextOn", nextOn)
                .update();
    }

    public void updateNextOn(long userId, long id, LocalDate nextOn) {
        jdbc.sql("UPDATE repeating_incomes SET next_on = :nextOn WHERE id = :id AND user_id = :userId")
                .param("nextOn", nextOn)
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    public int updateRepeating(long userId, long id, String description, BigDecimal amount) {
        return jdbc.sql("""
                UPDATE repeating_incomes SET description = :description, amount = :amount
                WHERE id = :id AND user_id = :userId
                """)
                .param("description", description)
                .param("amount", amount)
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    public int deleteRepeating(long userId, long id) {
        return jdbc.sql("DELETE FROM repeating_incomes WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .update();
    }
}
