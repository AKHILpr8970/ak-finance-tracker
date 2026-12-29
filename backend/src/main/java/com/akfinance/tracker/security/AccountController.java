package com.akfinance.tracker.security;

import com.akfinance.tracker.user.Role;
import com.akfinance.tracker.user.UserService;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** First-time setup, who is signed in, and changing your own password. */
@RestController
public class AccountController {

    public record Me(String username, Role role, boolean mustChangePassword) {
    }

    /** user is null when nobody is signed in. demo is true when the entries are invented. */
    public record AuthState(boolean setupNeeded, boolean demo, Me user) {
    }

    public record AdminSetup(String username, String password) {
    }

    public record PasswordChange(String currentPassword, String newPassword) {
    }

    private final UserService users;
    private final boolean demo;

    public AccountController(UserService users, Environment environment) {
        this.users = users;
        this.demo = environment.matchesProfiles("demo");
    }

    @GetMapping("/api/auth/state")
    public AuthState state(@AuthenticationPrincipal AccountPrincipal principal) {
        if (principal == null) {
            return new AuthState(users.isSetupNeeded(), demo, null);
        }
        return new AuthState(false, demo,
                new Me(principal.getUsername(), principal.getRole(), principal.isMustChangePassword()));
    }

    @PostMapping("/api/auth/setup")
    @ResponseStatus(HttpStatus.CREATED)
    public void createFirstAdmin(@RequestBody AdminSetup body) {
        users.createFirstAdmin(body.username(), body.password());
    }

    @PutMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AccountPrincipal principal,
            @RequestBody PasswordChange body) {
        users.changeOwnPassword(principal.getId(), body.currentPassword(), body.newPassword());
    }
}
