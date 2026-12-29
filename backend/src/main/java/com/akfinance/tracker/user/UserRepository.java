package com.akfinance.tracker.user;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private static final String SELECT =
            "SELECT id, username, password_hash, role, active, must_change_password FROM users ";

    private final JdbcClient jdbc;

    public UserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean isEmpty() {
        return jdbc.sql("SELECT NOT EXISTS (SELECT 1 FROM users)").query(Boolean.class).single();
    }

    public List<UserAccount> findAll() {
        return jdbc.sql(SELECT + "ORDER BY role, username").query(UserAccount.class).list();
    }

    public Optional<UserAccount> findById(long id) {
        return jdbc.sql(SELECT + "WHERE id = :id").param("id", id).query(UserAccount.class).optional();
    }

    public Optional<UserAccount> findByUsername(String username) {
        return jdbc.sql(SELECT + "WHERE username = :username")
                .param("username", username)
                .query(UserAccount.class)
                .optional();
    }

    /** Returns the new user's id. */
    public long insert(String username, String passwordHash, Role role, boolean mustChangePassword) {
        return jdbc.sql("""
                INSERT INTO users (username, password_hash, role, must_change_password)
                VALUES (:username, :hash, :role, :mustChange)
                RETURNING id
                """)
                .param("username", username)
                .param("hash", passwordHash)
                .param("role", role.name())
                .param("mustChange", mustChangePassword)
                .query(Long.class)
                .single();
    }

    public void updatePassword(long id, String passwordHash, boolean mustChangePassword) {
        jdbc.sql("UPDATE users SET password_hash = :hash, must_change_password = :mustChange WHERE id = :id")
                .param("hash", passwordHash)
                .param("mustChange", mustChangePassword)
                .param("id", id)
                .update();
    }

    public void updateActive(long id, boolean active) {
        jdbc.sql("UPDATE users SET active = :active WHERE id = :id")
                .param("active", active)
                .param("id", id)
                .update();
    }
}
