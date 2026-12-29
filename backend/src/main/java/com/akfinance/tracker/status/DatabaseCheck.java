package com.akfinance.tracker.status;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Checks whether the application can reach its own database. */
@Component
public class DatabaseCheck {

    private final JdbcTemplate jdbc;

    public DatabaseCheck(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean isReachable() {
        try {
            Integer result = jdbc.queryForObject("SELECT 1", Integer.class);
            return result != null && result == 1;
        } catch (DataAccessException ex) {
            return false;
        }
    }
}
