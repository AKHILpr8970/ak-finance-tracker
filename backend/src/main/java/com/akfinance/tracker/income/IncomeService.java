package com.akfinance.tracker.income;

import com.akfinance.tracker.common.Inputs;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncomeService {

    private static final int MAX_DESCRIPTION = 200;

    private final IncomeRepository incomes;

    public IncomeService(IncomeRepository incomes) {
        this.incomes = incomes;
    }

    @Transactional
    public List<Income> list(long userId, LocalDate from, LocalDate to) {
        addDueRepeating(userId);
        return incomes.find(userId, from, to);
    }

    @Transactional
    public List<RepeatingIncome> listRepeating(long userId) {
        addDueRepeating(userId);
        return incomes.findRepeating(userId);
    }

    @Transactional
    public void create(long userId, LocalDate receivedOn, String description, BigDecimal amount,
            IncomeKind kind, boolean monthly) {
        LocalDate date = Inputs.pastOrToday(receivedOn);
        String text = Inputs.text(description, MAX_DESCRIPTION, "description");
        BigDecimal checkedAmount = Inputs.amount(amount);
        if (monthly && kind(kind) == IncomeKind.CREDIT) {
            throw Inputs.badRequest("Only income can repeat every month.");
        }
        incomes.insert(userId, date, text, checkedAmount, kind(kind), null);
        if (monthly) {
            int day = date.getDayOfMonth();
            incomes.insertRepeating(userId, text, checkedAmount, day, RepeatingIncome.monthAfter(date, day));
        }
    }

    public void update(long userId, long id, LocalDate receivedOn, String description, BigDecimal amount,
            IncomeKind kind) {
        Inputs.requireFound(incomes.update(userId, id, Inputs.pastOrToday(receivedOn),
                Inputs.text(description, MAX_DESCRIPTION, "description"), Inputs.amount(amount), kind(kind)));
    }

    private static IncomeKind kind(IncomeKind kind) {
        return kind == null ? IncomeKind.INCOME : kind;
    }

    public void delete(long userId, long id) {
        Inputs.requireFound(incomes.delete(userId, id));
    }

    /** Changes only the months that have not been added yet. */
    @Transactional
    public void updateRepeating(long userId, long id, String description, BigDecimal amount) {
        addDueRepeating(userId);
        Inputs.requireFound(incomes.updateRepeating(userId, id,
                Inputs.text(description, MAX_DESCRIPTION, "description"), Inputs.amount(amount)));
    }

    /** Stops future months. Income that was already added stays. */
    @Transactional
    public void stopRepeating(long userId, long id) {
        addDueRepeating(userId);
        Inputs.requireFound(incomes.deleteRepeating(userId, id));
    }

    /** Adds every month that has arrived since the last time, for example after a holiday. */
    @Transactional
    public void addDueRepeating(long userId) {
        LocalDate today = LocalDate.now();
        for (RepeatingIncome repeating : incomes.lockDue(userId, today)) {
            LocalDate next = repeating.nextOn();
            while (!next.isAfter(today)) {
                incomes.insert(userId, next, repeating.description(), repeating.amount(),
                        IncomeKind.INCOME, null);
                next = RepeatingIncome.monthAfter(next, repeating.dayOfMonth());
            }
            incomes.updateNextOn(userId, repeating.id(), next);
        }
    }
}
