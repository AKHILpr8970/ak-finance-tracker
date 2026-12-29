package com.akfinance.tracker.expense;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every query is limited to one user's own expenses. */
@Repository
public class ExpenseRepository {

    private final JdbcClient jdbc;

    public ExpenseRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Filters that are null are not used. */
    public List<Expense> find(long userId, LocalDate from, LocalDate to, Long categoryId, String search) {
        return jdbc.sql("""
                SELECT e.id, e.spent_on, e.description, e.amount, e.category_id,
                       c.name AS category_name, e.source
                FROM expenses e
                JOIN categories c ON c.id = e.category_id
                WHERE e.user_id = :userId
                  AND (CAST(:from AS DATE) IS NULL OR e.spent_on >= CAST(:from AS DATE))
                  AND (CAST(:to AS DATE) IS NULL OR e.spent_on <= CAST(:to AS DATE))
                  AND (CAST(:categoryId AS BIGINT) IS NULL OR e.category_id = CAST(:categoryId AS BIGINT))
                  AND (CAST(:search AS TEXT) IS NULL
                       OR strpos(lower(e.description), lower(CAST(:search AS TEXT))) > 0)
                ORDER BY e.spent_on DESC, e.id DESC
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .param("categoryId", categoryId)
                .param("search", search)
                .query(Expense.class)
                .list();
    }

    public void insert(long userId, ExpenseInput expense) {
        insert(userId, expense, "TYPED", null);
    }

    public void insertFromStatement(long userId, ExpenseInput expense, String bankRef) {
        insert(userId, expense, "STATEMENT", bankRef);
    }

    private void insert(long userId, ExpenseInput expense, String source, String bankRef) {
        jdbc.sql("""
                INSERT INTO expenses (user_id, category_id, spent_on, description, amount, source, bank_ref)
                VALUES (:userId, :categoryId, :spentOn, :description, :amount, :source, :bankRef)
                """)
                .param("source", source)
                .param("bankRef", bankRef)
                .param("userId", userId)
                .param("categoryId", expense.categoryId())
                .param("spentOn", expense.spentOn())
                .param("description", expense.description())
                .param("amount", expense.amount())
                .update();
    }

    public int update(long userId, long id, ExpenseInput expense) {
        return jdbc.sql("""
                UPDATE expenses
                SET category_id = :categoryId, spent_on = :spentOn, description = :description, amount = :amount
                WHERE id = :id AND user_id = :userId
                """)
                .param("categoryId", expense.categoryId())
                .param("spentOn", expense.spentOn())
                .param("description", expense.description())
                .param("amount", expense.amount())
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    public int delete(long userId, long id) {
        return jdbc.sql("DELETE FROM expenses WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .update();
    }
}
