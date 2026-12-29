package com.akfinance.tracker.status;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Uses a stand-in for the database, so it runs without PostgreSQL. */
@WebMvcTest(StatusController.class)
@AutoConfigureMockMvc(addFilters = false)
class StatusControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DatabaseCheck databaseCheck;

    @Test
    void reportsConnectedDatabase() throws Exception {
        when(databaseCheck.isReachable()).thenReturn(true);

        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app").value("AK finance tracker"))
                .andExpect(jsonPath("$.databaseConnected").value(true));
    }

    @Test
    void reportsUnreachableDatabase() throws Exception {
        when(databaseCheck.isReachable()).thenReturn(false);

        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.databaseConnected").value(false));
    }
}
