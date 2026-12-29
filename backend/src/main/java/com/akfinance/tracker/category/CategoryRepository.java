package com.akfinance.tracker.category;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every query is limited to one user's own categories. */
@Repository
public class CategoryRepository {

    private static final List<String> STARTING_CATEGORIES = List.of(
            "Food", "Transport", "Rent", "Bills", "Shopping", "Health", "Entertainment", "ATM withdrawal", "Other");

    private final JdbcClient jdbc;

    public CategoryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void addStartingCategories(long userId) {
        STARTING_CATEGORIES.forEach(name -> insert(userId, name));
    }

    public List<Category> findAll(long userId) {
        return jdbc.sql("SELECT id, name FROM categories WHERE user_id = :userId ORDER BY lower(name)")
                .param("userId", userId)
                .query(Category.class)
                .list();
    }

    public boolean exists(long userId, long id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM categories WHERE id = :id AND user_id = :userId)")
                .param("id", id)
                .param("userId", userId)
                .query(Boolean.class)
                .single();
    }

    public void insert(long userId, String name) {
        jdbc.sql("INSERT INTO categories (user_id, name) VALUES (:userId, :name)")
                .param("userId", userId)
                .param("name", name)
                .update();
    }

    public int rename(long userId, long id, String name) {
        return jdbc.sql("UPDATE categories SET name = :name WHERE id = :id AND user_id = :userId")
                .param("name", name)
                .param("id", id)
                .param("userId", userId)
                .update();
    }

    /** Fails with DataIntegrityViolationException while expenses still use the category. */
    public int delete(long userId, long id) {
        return jdbc.sql("DELETE FROM categories WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .update();
    }
}
