package com.akfinance.tracker.income;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class IncomeServiceTest {

    private final IncomeRepository incomes = mock(IncomeRepository.class);
    private final IncomeService service = new IncomeService(incomes);

    @Test
    void shortMonthsUseTheirLastDayAndLongMonthsGoBack() {
        LocalDate february = RepeatingIncome.monthAfter(LocalDate.of(2027, 1, 31), 31);
        assertThat(february).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(RepeatingIncome.monthAfter(february, 31)).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(RepeatingIncome.monthAfter(LocalDate.of(2026, 12, 5), 5)).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    void addsEveryMonthThatWasMissed() {
        LocalDate firstOfMonth = LocalDate.now().withDayOfMonth(1);
        BigDecimal salary = new BigDecimal("50000");
        when(incomes.lockDue(anyLong(), any())).thenReturn(
                List.of(new RepeatingIncome(7, "Salary", salary, 1, firstOfMonth.minusMonths(2))));

        service.list(2, null, null);

        verify(incomes, times(3)).insert(eq(2L), any(), eq("Salary"), eq(salary), eq(IncomeKind.INCOME), any());
        verify(incomes).insert(2, firstOfMonth, "Salary", salary, IncomeKind.INCOME, null);
        verify(incomes).updateNextOn(2, 7, firstOfMonth.plusMonths(1));
    }
}
