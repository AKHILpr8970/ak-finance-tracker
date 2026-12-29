package com.akfinance.tracker.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.akfinance.tracker.income.IncomeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DashboardServiceTest {

    @Test
    void quartersAndYearsStartInJanuary() {
        LocalDate date = LocalDate.of(2026, 12, 29);
        assertThat(Period.QUARTER.firstDay(date)).isEqualTo("2026-10-01");
        assertThat(Period.QUARTER.lastDay(date)).isEqualTo("2026-12-31");
        assertThat(Period.QUARTER.firstDay(LocalDate.of(2026, 3, 31))).isEqualTo("2026-01-01");
        assertThat(Period.YEAR.firstDay(date)).isEqualTo("2026-01-01");
        assertThat(Period.YEAR.parts(date)).hasSize(12);
        assertThat(Period.MONTH.parts(LocalDate.of(2028, 2, 10))).hasSize(29);
        assertThat(Period.DAY.parts(date)).containsExactly(date);
    }

    @Test
    void addsUpTheMonthsOfAQuarter() {
        DashboardRepository totals = mock(DashboardRepository.class);
        IncomeService incomes = mock(IncomeService.class);
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        when(totals.incomeByPart(2, from, to, false)).thenReturn(Map.of(from, new BigDecimal("100.00")));
        when(totals.creditsByPart(2, from, to, false)).thenReturn(Map.of(from, new BigDecimal("5.00")));
        when(totals.expensesByPart(2, from, to, false)).thenReturn(Map.of(
                from, new BigDecimal("30.10"), LocalDate.of(2026, 12, 1), new BigDecimal("90.20")));

        var dashboard = new DashboardService(totals, incomes).load(2, Period.QUARTER, LocalDate.of(2026, 11, 5));

        assertThat(dashboard.parts()).hasSize(3);
        assertThat(dashboard.parts().get(1).expenses()).isZero();
        assertThat(dashboard.expenses()).isEqualByComparingTo("120.30");
        assertThat(dashboard.income()).isEqualByComparingTo("100.00");
        assertThat(dashboard.balance()).isEqualByComparingTo("-15.30");
        verify(incomes).addDueRepeating(2);
    }
}
