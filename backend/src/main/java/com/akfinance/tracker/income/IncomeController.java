package com.akfinance.tracker.income;

import com.akfinance.tracker.security.AccountPrincipal;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IncomeController {

    public record NewIncome(LocalDate receivedOn, String description, BigDecimal amount, IncomeKind kind,
            boolean monthly) {
    }

    public record IncomeChange(LocalDate receivedOn, String description, BigDecimal amount, IncomeKind kind) {
    }

    public record RepeatingChange(String description, BigDecimal amount) {
    }

    private final IncomeService service;

    public IncomeController(IncomeService service) {
        this.service = service;
    }

    @GetMapping("/api/incomes")
    public List<Income> list(@AuthenticationPrincipal AccountPrincipal user,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return service.list(user.getId(), from, to);
    }

    @PostMapping("/api/incomes")
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@AuthenticationPrincipal AccountPrincipal user, @RequestBody NewIncome body) {
        service.create(user.getId(), body.receivedOn(), body.description(), body.amount(), body.kind(),
                body.monthly());
    }

    @PutMapping("/api/incomes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
            @RequestBody IncomeChange body) {
        service.update(user.getId(), id, body.receivedOn(), body.description(), body.amount(), body.kind());
    }

    @DeleteMapping("/api/incomes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        service.delete(user.getId(), id);
    }

    @GetMapping("/api/repeating-incomes")
    public List<RepeatingIncome> listRepeating(@AuthenticationPrincipal AccountPrincipal user) {
        return service.listRepeating(user.getId());
    }

    @PutMapping("/api/repeating-incomes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateRepeating(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
            @RequestBody RepeatingChange body) {
        service.updateRepeating(user.getId(), id, body.description(), body.amount());
    }

    @DeleteMapping("/api/repeating-incomes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopRepeating(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        service.stopRepeating(user.getId(), id);
    }
}
