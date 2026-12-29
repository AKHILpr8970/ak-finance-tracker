package com.akfinance.tracker.expense;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseInput(LocalDate spentOn, String description, BigDecimal amount, Long categoryId) {
}
