package com.akfinance.tracker.category;

import com.akfinance.tracker.common.Inputs;
import com.akfinance.tracker.security.AccountPrincipal;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    public record CategoryInput(String name) {
    }

    private final CategoryRepository categories;

    public CategoryController(CategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    public List<Category> list(@AuthenticationPrincipal AccountPrincipal user) {
        return categories.findAll(user.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@AuthenticationPrincipal AccountPrincipal user, @RequestBody CategoryInput body) {
        String name = Inputs.text(body.name(), 40, "category name");
        try {
            categories.insert(user.getId(), name);
        } catch (DuplicateKeyException ex) {
            throw Inputs.conflict("You already have a category with that name.");
        }
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
            @RequestBody CategoryInput body) {
        String name = Inputs.text(body.name(), 40, "category name");
        try {
            Inputs.requireFound(categories.rename(user.getId(), id, name));
        } catch (DuplicateKeyException ex) {
            throw Inputs.conflict("You already have a category with that name.");
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        try {
            Inputs.requireFound(categories.delete(user.getId(), id));
        } catch (DataIntegrityViolationException ex) {
            throw Inputs.conflict("Expenses still use this category. Move them to another category first.");
        }
    }
}
