package com.akfinance.tracker.user;

import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.security.AccountPrincipal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 10;
    /** BCrypt cannot use more than this many bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final CategoryRepository categories;
    private final PasswordEncoder encoder;
    private final SessionRegistry sessions;

    public UserService(UserRepository users, CategoryRepository categories, PasswordEncoder encoder,
            SessionRegistry sessions) {
        this.users = users;
        this.categories = categories;
        this.encoder = encoder;
        this.sessions = sessions;
    }

    public static String normalizeUsername(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    public boolean isSetupNeeded() {
        return users.isEmpty();
    }

    /** Creates the only admin. Works only while there are no accounts at all. */
    @Transactional
    public void createFirstAdmin(String username, String password) {
        if (!users.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "The admin account already exists.");
        }
        insert(username, password, Role.ADMIN, false);
    }

    public List<UserAccount> list() {
        return users.findAll();
    }

    /** The admin picks a temporary password, which the user must replace at first sign-in. */
    @Transactional
    public void createUser(String username, String temporaryPassword) {
        insert(username, temporaryPassword, Role.USER, true);
    }

    public void resetPassword(long id, String temporaryPassword) {
        UserAccount account = findManagedUser(id);
        users.updatePassword(id, hash(temporaryPassword), true);
        endSessions(account);
    }

    public void setActive(long id, boolean active) {
        UserAccount account = findManagedUser(id);
        users.updateActive(id, active);
        if (!active) {
            endSessions(account);
        }
    }

    public void changeOwnPassword(long id, String currentPassword, String newPassword) {
        UserAccount account = users.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Account not found."));
        if (currentPassword == null || !encoder.matches(currentPassword, account.passwordHash())) {
            throw error(HttpStatus.BAD_REQUEST, "The current password is wrong.");
        }
        if (currentPassword.equals(newPassword)) {
            throw error(HttpStatus.BAD_REQUEST, "The new password must be different from the current one.");
        }
        users.updatePassword(id, hash(newPassword), false);
        endSessions(account);
    }

    private UserAccount findManagedUser(long id) {
        UserAccount account = users.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "User not found."));
        if (account.role() == Role.ADMIN) {
            throw error(HttpStatus.BAD_REQUEST, "The admin account cannot be changed here.");
        }
        return account;
    }

    private void insert(String username, String password, Role role, boolean mustChangePassword) {
        String name = normalizeUsername(username);
        if (!name.matches("[a-z0-9._-]{3,30}")) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Use 3 to 30 letters, numbers, dots, dashes or underscores for the username.");
        }
        try {
            long id = users.insert(name, hash(password), role, mustChangePassword);
            categories.addStartingCategories(id);
        } catch (DuplicateKeyException ex) {
            throw error(HttpStatus.CONFLICT, "That username is already taken.");
        }
    }

    private String hash(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Use at least " + MIN_PASSWORD_LENGTH + " characters for the password.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw error(HttpStatus.BAD_REQUEST, "That password is too long.");
        }
        return encoder.encode(password);
    }

    /** Signs the user out everywhere, so a switched-off account stops working at once. */
    private void endSessions(UserAccount account) {
        sessions.getAllSessions(new AccountPrincipal(account), false).forEach(SessionInformation::expireNow);
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
