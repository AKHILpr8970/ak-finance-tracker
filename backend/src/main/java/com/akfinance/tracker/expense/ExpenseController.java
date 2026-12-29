package com.akfinance.tracker.expense;

import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.common.Inputs;
import com.akfinance.tracker.security.AccountPrincipal;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseRepository expenses;
    private final CategoryRepository categories;

    public ExpenseController(ExpenseRepository expenses, CategoryRepository categories) {
        this.expenses = expenses;
        this.categories = categories;
    }

    @GetMapping
    public List<Expense> list(@AuthenticationPrincipal AccountPrincipal user,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String search) {
        String text = search == null || search.isBlank() ? null : search.strip();
        return expenses.find(user.getId(), from, to, categoryId, text);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@AuthenticationPrincipal AccountPrincipal user, @RequestBody ExpenseInput body) {
        expenses.insert(user.getId(), check(user, body));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
            @RequestBody ExpenseInput body) {
        Inputs.requireFound(expenses.update(user.getId(), id, check(user, body)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        Inputs.requireFound(expenses.delete(user.getId(), id));
    }

    private ExpenseInput check(AccountPrincipal user, ExpenseInput body) {
        if (body.categoryId() == null || !categories.exists(user.getId(), body.categoryId())) {
            throw Inputs.badRequest("Choose a category.");
        }
        return new ExpenseInput(
                Inputs.pastOrToday(body.spentOn()),
                Inputs.text(body.description(), 200, "description"),
                Inputs.amount(body.amount()),
                body.categoryId());
    }
}
