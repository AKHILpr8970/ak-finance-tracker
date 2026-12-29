package com.akfinance.tracker.expense;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.security.AccountPrincipal;
import com.akfinance.tracker.security.SecurityConfig;
import com.akfinance.tracker.user.Role;
import com.akfinance.tracker.user.UserAccount;
import com.akfinance.tracker.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(ExpenseController.class)
@Import(SecurityConfig.class)
class ExpenseControllerTest {

    private static final AccountPrincipal SARA =
            new AccountPrincipal(new UserAccount(2, "sara", "hash", Role.USER, true, false));

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ExpenseRepository expenses;

    @MockitoBean
    private CategoryRepository categories;

    @MockitoBean
    private UserRepository users;

    @BeforeEach
    void saraOwnsCategoryFive() {
        when(categories.exists(2, 5)).thenReturn(true);
    }

    private ResultActions create(String date, String amount, long categoryId) throws Exception {
        return mvc.perform(post("/api/expenses").with(csrf()).with(user(SARA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"spentOn":"%s","description":" Lunch ","amount":"%s","categoryId":%d}
                        """.formatted(date, amount, categoryId)));
    }

    @Test
    void savesForTheSignedInUser() throws Exception {
        create("2026-01-15", "120.50", 5).andExpect(status().isCreated());
        verify(expenses).insert(2,
                new ExpenseInput(LocalDate.of(2026, 1, 15), "Lunch", new BigDecimal("120.50"), 5L));
    }

    @Test
    void refusesInvalidInput() throws Exception {
        create("2026-01-15", "0", 5).andExpect(status().isBadRequest());
        create("2026-01-15", "-5", 5).andExpect(status().isBadRequest());
        create("2026-01-15", "1.234", 5).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Use at most two decimal places for the amount."));
        create(LocalDate.now().plusDays(1).toString(), "10", 5).andExpect(status().isBadRequest());
        verify(expenses, never()).insert(anyLong(), any());
    }

    @Test
    void refusesAnotherUsersCategory() throws Exception {
        create("2026-01-15", "10", 6).andExpect(status().isBadRequest());
        verify(expenses, never()).insert(anyLong(), any());
    }

    @Test
    void anotherUsersExpenseLooksMissing() throws Exception {
        when(expenses.update(eq(2L), eq(99L), any())).thenReturn(0);
        mvc.perform(put("/api/expenses/99").with(csrf()).with(user(SARA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spentOn\":\"2026-01-15\",\"description\":\"x\",\"amount\":1,\"categoryId\":5}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void needsSignIn() throws Exception {
        mvc.perform(get("/api/expenses")).andExpect(status().isUnauthorized());
    }
}
