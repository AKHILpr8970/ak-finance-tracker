package com.akfinance.tracker.user;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** User management. SecurityConfig allows only the admin to reach these addresses. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    public record UserView(long id, String username, Role role, boolean active, boolean mustChangePassword) {
    }

    public record NewUser(String username, String password) {
    }

    public record NewPassword(String password) {
    }

    public record ActiveChange(boolean active) {
    }

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserView> list() {
        return service.list().stream()
                .map(u -> new UserView(u.id(), u.username(), u.role(), u.active(), u.mustChangePassword()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@RequestBody NewUser body) {
        service.createUser(body.username(), body.password());
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable long id, @RequestBody NewPassword body) {
        service.resetPassword(id, body.password());
    }

    @PutMapping("/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setActive(@PathVariable long id, @RequestBody ActiveChange body) {
        service.setActive(id, body.active());
    }
}
