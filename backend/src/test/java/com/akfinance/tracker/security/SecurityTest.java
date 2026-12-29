package com.akfinance.tracker.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.user.Role;
import com.akfinance.tracker.user.UserAccount;
import com.akfinance.tracker.user.UserController;
import com.akfinance.tracker.user.UserRepository;
import com.akfinance.tracker.user.UserService;
import java.util.List;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Uses a stand-in for the users table, so it runs without PostgreSQL. */
@WebMvcTest({AccountController.class, UserController.class})
@Import({SecurityConfig.class, UserService.class})
class SecurityTest {

    private static final String PASSWORD = "correct-horse-1";
    private static final String HASH = new BCryptPasswordEncoder().encode(PASSWORD);

    private static final UserAccount ADMIN = new UserAccount(1, "admin", HASH, Role.ADMIN, true, false);
    private static final UserAccount SARA = new UserAccount(2, "sara", HASH, Role.USER, true, false);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserRepository users;

    @MockitoBean
    private CategoryRepository categories;

    private int login(UserAccount account, String password) throws Exception {
        when(users.findByUsername(account.username())).thenReturn(Optional.of(account));
        return mvc.perform(post("/api/auth/login").with(csrf())
                        .param("username", account.username()).param("password", password))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void signsInOnlyWithTheRightPassword() throws Exception {
        assertThat(login(SARA, PASSWORD)).isEqualTo(204);
        assertThat(login(SARA, "wrong-password")).isEqualTo(401);
    }

    @Test
    void switchedOffAccountCannotSignIn() throws Exception {
        assertThat(login(new UserAccount(3, "old", HASH, Role.USER, false, false), PASSWORD)).isEqualTo(401);
    }

    @Test
    void userListNeedsTheAdmin() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").with(user(new AccountPrincipal(SARA)))).andExpect(status().isForbidden());
    }

    @Test
    void userListNeverContainsPasswordHashes() throws Exception {
        when(users.findAll()).thenReturn(List.of(ADMIN, SARA));
        mvc.perform(get("/api/users").with(user(new AccountPrincipal(ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].username").value("sara"))
                .andExpect(content().string(Matchers.not(Matchers.containsString("$2a$"))));
    }

    @Test
    void temporaryPasswordMustBeReplacedFirst() throws Exception {
        var principal = new AccountPrincipal(new UserAccount(4, "new", HASH, Role.USER, true, true));
        mvc.perform(get("/api/anything").with(user(principal))).andExpect(status().isForbidden());
    }

    @Test
    void changesAreRefusedWithoutTheCsrfToken() throws Exception {
        mvc.perform(post("/api/users").with(user(new AccountPrincipal(ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new\",\"password\":\"long-enough-1\"}"))
                .andExpect(status().isForbidden());
        verify(users, never()).insert(any(), any(), any(), anyBoolean());
    }

    @Test
    void newUsersGetAHashedTemporaryPassword() throws Exception {
        mvc.perform(post("/api/users").with(csrf()).with(user(new AccountPrincipal(ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\" Ravi \",\"password\":\"long-enough-1\"}"))
                .andExpect(status().isCreated());
        var hash = ArgumentCaptor.forClass(String.class);
        verify(users).insert(eq("ravi"), hash.capture(), eq(Role.USER), eq(true));
        assertThat(new BCryptPasswordEncoder().matches("long-enough-1", hash.getValue())).isTrue();
    }

    @Test
    void setupIsRefusedOnceAnAccountExists() throws Exception {
        when(users.isEmpty()).thenReturn(false);
        mvc.perform(post("/api/auth/setup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"second\",\"password\":\"long-enough-1\"}"))
                .andExpect(status().isConflict());
        verify(users, never()).insert(anyString(), anyString(), any(), anyBoolean());
    }

    @Test
    void adminAccountCannotBeSwitchedOff() throws Exception {
        when(users.findById(1)).thenReturn(Optional.of(ADMIN));
        mvc.perform(put("/api/users/1/active").with(csrf()).with(user(new AccountPrincipal(ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isBadRequest());
        verify(users, never()).updateActive(anyLong(), anyBoolean());
    }
}
