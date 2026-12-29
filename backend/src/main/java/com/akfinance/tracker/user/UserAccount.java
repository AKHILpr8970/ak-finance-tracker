package com.akfinance.tracker.user;

/** One row of the users table. Never send this to the browser: it holds the password hash. */
public record UserAccount(
        long id,
        String username,
        String passwordHash,
        Role role,
        boolean active,
        boolean mustChangePassword) {
}
