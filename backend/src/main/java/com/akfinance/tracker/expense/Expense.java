package com.akfinance.tracker.expense;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Expense(
        long id,
        LocalDate spentOn,
        String description,
        BigDecimal amount,
        long categoryId,
        String categoryName,
        String source) {
}
