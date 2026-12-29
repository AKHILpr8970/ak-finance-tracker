package com.akfinance.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.expense.Expense;
import com.akfinance.tracker.expense.ExpenseRepository;
import com.akfinance.tracker.security.AccountPrincipal;
import com.akfinance.tracker.user.Role;
import com.akfinance.tracker.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs the whole backend against a real PostgreSQL database called ak_finance_test.
 * Skipped unless TEST_DATABASE_PASSWORD is set. Every test is rolled back.
 */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:postgresql://localhost:5432/ak_finance_test",
    "spring.datasource.password=${TEST_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DATABASE_PASSWORD", matches = ".+")
@Transactional
class DatabaseIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private ExpenseRepository expenses;

    private AccountPrincipal asha;
    private AccountPrincipal ravi;

    @BeforeEach
    void twoUsers() {
        asha = createUser("test.asha");
        ravi = createUser("test.ravi");
    }

    private AccountPrincipal createUser(String name) {
        categories.addStartingCategories(users.insert(name, "hash", Role.USER, false));
        return new AccountPrincipal(users.findByUsername(name).orElseThrow());
    }

    private long firstCategory(AccountPrincipal owner) {
        return categories.findAll(owner.getId()).getFirst().id();
    }

    private void save(AccountPrincipal owner, String path, String json) throws Exception {
        mvc.perform(post(path).with(csrf()).with(user(owner)).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void dashboardKeepsCreditsApartFromIncome() throws Exception {
        save(asha, "/api/incomes",
                "{\"receivedOn\":\"2026-02-01\",\"description\":\"Pay\",\"amount\":\"1000\",\"kind\":\"INCOME\",\"monthly\":false}");
        save(asha, "/api/statements/save", """
                [{"type":"CREDIT","date":"2026-02-02","description":"Friend","amount":"50.25"},
                 {"type":"EXPENSE","date":"2026-03-03","description":"Shoes","amount":"300.10","categoryId":%d}]
                """.formatted(firstCategory(asha)));

        mvc.perform(get("/api/dashboard?period=QUARTER&date=2026-03-31").with(user(asha)))
                .andExpect(jsonPath("$.income").value(1000.0))
                .andExpect(jsonPath("$.credits").value(50.25))
                .andExpect(jsonPath("$.expenses").value(300.10))
                .andExpect(jsonPath("$.balance").value(750.15))
                .andExpect(jsonPath("$.parts.length()").value(3));
    }

    @Test
    void usersCannotReachEachOthersRecords() throws Exception {
        save(asha, "/api/expenses",
                "{\"spentOn\":\"2026-02-01\",\"description\":\"Lunch\",\"amount\":\"90\",\"categoryId\":%d}"
                        .formatted(firstCategory(asha)));
        Expense lunch = expenses.find(asha.getId(), null, null, null, null).getFirst();

        mvc.perform(get("/api/expenses").with(user(ravi))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/expenses/" + lunch.id()).with(csrf()).with(user(ravi)))
                .andExpect(status().isNotFound());
        assertThat(expenses.find(asha.getId(), null, null, null, "LUNCH")).hasSize(1);
    }

    @Test
    void statementCannotUseAnotherUsersCategory() throws Exception {
        mvc.perform(post("/api/statements/save").with(csrf()).with(user(ravi))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                [{"type":"CREDIT","date":"2026-02-02","description":"Friend","amount":"50"},
                                 {"type":"EXPENSE","date":"2026-02-03","description":"Shoes","amount":"9","categoryId":%d}]
                                """.formatted(firstCategory(asha))))
                .andExpect(status().isBadRequest());
    }
}
