package com.akfinance.tracker.income;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Income(long id, LocalDate receivedOn, String description, BigDecimal amount, IncomeKind kind) {
}
