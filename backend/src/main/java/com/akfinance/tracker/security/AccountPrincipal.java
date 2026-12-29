package com.akfinance.tracker.security;

import com.akfinance.tracker.user.Role;
import com.akfinance.tracker.user.UserAccount;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** The signed-in user. The parent class compares users by username, which never changes. */
public class AccountPrincipal extends User {

    /** Held only by users who do not have to replace a temporary password first. */
    public static final String READY = "ACCOUNT_READY";

    private final long id;
    private final Role role;
    private final boolean mustChangePassword;

    public AccountPrincipal(UserAccount account) {
        super(account.username(), account.passwordHash(), account.active(), true, true, true, authorities(account));
        this.id = account.id();
        this.role = account.role();
        this.mustChangePassword = account.mustChangePassword();
    }

    private static List<GrantedAuthority> authorities(UserAccount account) {
        List<GrantedAuthority> result = new ArrayList<>();
        result.add(new SimpleGrantedAuthority("ROLE_" + account.role()));
        if (!account.mustChangePassword()) {
            result.add(new SimpleGrantedAuthority(READY));
        }
        return result;
    }

    public long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }
}
