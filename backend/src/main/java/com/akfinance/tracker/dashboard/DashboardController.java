package com.akfinance.tracker.dashboard;

import com.akfinance.tracker.dashboard.DashboardService.Dashboard;
import com.akfinance.tracker.security.AccountPrincipal;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    /** Totals for the period that contains the given date. */
    @GetMapping("/api/dashboard")
    public Dashboard dashboard(@AuthenticationPrincipal AccountPrincipal user,
            @RequestParam Period period, @RequestParam LocalDate date) {
        return service.load(user.getId(), period, date);
    }
}
