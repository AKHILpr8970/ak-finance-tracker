package com.akfinance.tracker.status;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatusController {

    public record Status(String app, boolean databaseConnected) {
    }

    private final DatabaseCheck databaseCheck;

    public StatusController(DatabaseCheck databaseCheck) {
        this.databaseCheck = databaseCheck;
    }

    @GetMapping("/api/status")
    public Status status() {
        return new Status("AK finance tracker", databaseCheck.isReachable());
    }
}
