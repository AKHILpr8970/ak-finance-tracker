package com.akfinance.tracker.dashboard;

import com.akfinance.tracker.dashboard.DashboardRepository.CategoryTotal;
import com.akfinance.tracker.income.IncomeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    /** One day or one month inside the period. */
    public record Part(LocalDate start, BigDecimal income, BigDecimal credits, BigDecimal expenses) {
    }

    /** The balance is income plus credits minus expenses. */
    public record Dashboard(
            LocalDate from,
            LocalDate to,
            BigDecimal income,
            BigDecimal credits,
            BigDecimal expenses,
            BigDecimal balance,
            List<Part> parts,
            List<CategoryTotal> categories) {
    }

    private final DashboardRepository totals;
    private final IncomeService incomes;

    public DashboardService(DashboardRepository totals, IncomeService incomes) {
        this.totals = totals;
        this.incomes = incomes;
    }

    @Transactional
    public Dashboard load(long userId, Period period, LocalDate date) {
        incomes.addDueRepeating(userId);

        LocalDate from = period.firstDay(date);
        LocalDate to = period.lastDay(date);
        Map<LocalDate, BigDecimal> income = totals.incomeByPart(userId, from, to, period.isSplitIntoDays());
        Map<LocalDate, BigDecimal> credits = totals.creditsByPart(userId, from, to, period.isSplitIntoDays());
        Map<LocalDate, BigDecimal> expenses = totals.expensesByPart(userId, from, to, period.isSplitIntoDays());
        List<Part> parts = period.parts(date).stream()
                .map(start -> new Part(start,
                        income.getOrDefault(start, BigDecimal.ZERO),
                        credits.getOrDefault(start, BigDecimal.ZERO),
                        expenses.getOrDefault(start, BigDecimal.ZERO)))
                .toList();

        BigDecimal totalIncome = sum(parts, Part::income);
        BigDecimal totalCredits = sum(parts, Part::credits);
        BigDecimal totalExpenses = sum(parts, Part::expenses);
        return new Dashboard(from, to, totalIncome, totalCredits, totalExpenses,
                totalIncome.add(totalCredits).subtract(totalExpenses), parts, totals.expensesByCategory(userId, from, to));
    }

    private static BigDecimal sum(List<Part> parts, Function<Part, BigDecimal> value) {
        return parts.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
