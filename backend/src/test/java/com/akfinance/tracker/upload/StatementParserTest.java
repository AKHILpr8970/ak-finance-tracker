package com.akfinance.tracker.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.akfinance.tracker.upload.ExistingEntries.Entry;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** All statement lines here are invented. */
class StatementParserTest {

    private static final RawRow HEADER = new RawRow("Date", "Value Date", "Particulars", "Tran ID",
            "Withdrawals", "Deposits", "Balance", "DR\n/CR");
    private static final RawRow OPENING = new RawRow("", "", "Opening Balance", "", "", "", "1000.00", "Cr");
    private static final RawRow TOTAL = new RawRow("", "", "GRAND TOTAL", "", "300.0", "50.0", "", "");

    private static RawRow row(String date, String withdrawal, String deposit, String balance) {
        return new RawRow(date, date, "Test", "S1", withdrawal, deposit, balance, "Cr");
    }

    @Test
    void readsTransactionsAndLeavesOutTheOtherRows() {
        var result = StatementParser.parse(List.of(HEADER, OPENING,
                row("01-DEC-2026", "300.00", "", "700.00"), row("02-DEC-2026", "", "50.00", "750.00"), TOTAL), true);

        assertThat(result).hasSize(2).noneMatch(t -> t.checkAmount() || t.checkDate());
        assertThat(result.get(0).date()).isEqualTo("2026-12-01");
        assertThat(result.get(0).amount()).isEqualByComparingTo("300");
        assertThat(result.get(0).moneyIn()).isFalse();
        assertThat(result.get(1).moneyIn()).isTrue();
    }

    @Test
    void offersTheAmountThatFitsTheBalanceAndMarksIt() {
        var result = StatementParser.parse(List.of(OPENING,
                row("01-DEC-2026", "800.00", "", "700.00"), row("02-DEC-2026", "100.00", "", "600.00")), false);

        assertThat(result.get(0).amount()).isEqualByComparingTo("300");
        assertThat(result.get(0).checkAmount()).isTrue();
        assertThat(result.get(1).checkAmount()).isFalse();
    }

    @Test
    void keepsAndMarksRowsThatCannotBeRead() {
        var result = StatementParser.parse(List.of(OPENING, row("?", "?", "", "?")), false);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().amount()).isNull();
        assertThat(result.getFirst().checkAmount()).isTrue();
        assertThat(result.getFirst().checkDate()).isTrue();
    }

    @Test
    void marksADateThatIsOutOfOrder() {
        var result = StatementParser.parse(List.of(OPENING, row("05-DEC-2026", "1.00", "", "999.00"),
                row("08-DEC-2026", "1.00", "", "998.00"), row("06-DEC-2026", "1.00", "", "997.00"),
                row("06-DEC-2026", "1.00", "", "996.00")), false);

        assertThat(result).anyMatch(StatementParser.Transaction::checkDate);
    }

    @Test
    void describesThePayment() {
        assertThat(Particulars.of("UPIOUT/123456789012\n/demoshop@okdemo/UPI/5812"))
                .isEqualTo(new Particulars("UPI to demoshop@okdemo", "Food", false));
        assertThat(Particulars.of("UPIOUT/123456789012/demo-\nshop@okdemo/UPI/0000").description())
                .isEqualTo("UPI to demo-shop@okdemo");
        assertThat(Particulars.of("UPI IN/123456789012\n/friend@okdemo/0000").description())
                .isEqualTo("UPI from friend@okdemo");
        assertThat(Particulars.of("TO ATM/1234/FBL-\nSAMPLETOWN \\DEMO"))
                .isEqualTo(new Particulars("ATM withdrawal SAMPLETOWN DEMO", "ATM withdrawal", false));
        assertThat(Particulars.of("POS/123456/EXAMPLE SILKS\n\\Sampletown /13:22").description())
                .isEqualTo("Card payment EXAMPLE SILKS");
        assertThat(Particulars.of("Salary").earned()).isTrue();
        assertThat(Particulars.of("SBINT:01-09-2026 to 30-11-2026").earned()).isTrue();
    }

    @Test
    void recognisesEntriesThatAreAlreadySaved() {
        LocalDate day = LocalDate.of(2026, 12, 3);
        Entry payment = new Entry(false, false, day, "Lunch", BigDecimal.TEN, null);
        var saved = new ArrayList<>(List.of(payment));
        assertThat(ExistingEntries.removeMatch(saved, payment)).isTrue();
        assertThat(ExistingEntries.removeMatch(saved, payment)).as("a second equal payment is new").isFalse();

        Entry monthly = new Entry(true, true, day.withDayOfMonth(1), "Salary", BigDecimal.TEN, null);
        assertThat(ExistingEntries.isSame(monthly, new Entry(true, true, day, "Salary", BigDecimal.ONE, "S1"))).isTrue();
        assertThat(ExistingEntries.isSame(monthly, new Entry(true, false, day, "UPI from x", BigDecimal.TEN, "S1")))
                .isFalse();
    }
}
