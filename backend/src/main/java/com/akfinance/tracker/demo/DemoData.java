package com.akfinance.tracker.demo;

import com.akfinance.tracker.category.Category;
import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.expense.ExpenseInput;
import com.akfinance.tracker.expense.ExpenseRepository;
import com.akfinance.tracker.income.IncomeKind;
import com.akfinance.tracker.income.IncomeRepository;
import com.akfinance.tracker.income.IncomeService;
import com.akfinance.tracker.user.UserAccount;
import com.akfinance.tracker.user.UserRepository;
import com.akfinance.tracker.user.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Fills the empty demo database with a year of invented entries. Runs only in demo mode. */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);
    private static final String DATABASE = "ak_finance_demo";
    private static final String USERNAME = "demo";
    private static final String PASSWORD = "demo-password";

    private record Spending(String description, String category, int least, int most, int chance) {
    }

    /** chance is how likely the spending is on any one day, in percent. */
    private static final List<Spending> DAILY = List.of(
            new Spending("Groceries", "Food", 250, 1400, 28),
            new Spending("Lunch", "Food", 80, 350, 40),
            new Spending("Dinner with friends", "Food", 500, 1800, 7),
            new Spending("Bus ticket", "Transport", 20, 90, 35),
            new Spending("Petrol", "Transport", 300, 1200, 9),
            new Spending("Clothes", "Shopping", 700, 3500, 4),
            new Spending("Household items", "Shopping", 200, 1500, 7),
            new Spending("Pharmacy", "Health", 100, 900, 5),
            new Spending("Cinema", "Entertainment", 200, 700, 5),
            new Spending("ATM withdrawal", "ATM withdrawal", 500, 3000, 4));

    private final JdbcClient jdbc;
    private final UserRepository users;
    private final UserService userService;
    private final CategoryRepository categories;
    private final ExpenseRepository expenses;
    private final IncomeRepository incomes;
    private final IncomeService incomeService;

    public DemoData(JdbcClient jdbc, UserRepository users, UserService userService, CategoryRepository categories,
            ExpenseRepository expenses, IncomeRepository incomes, IncomeService incomeService) {
        this.jdbc = jdbc;
        this.users = users;
        this.userService = userService;
        this.categories = categories;
        this.expenses = expenses;
        this.incomes = incomes;
        this.incomeService = incomeService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String database = jdbc.sql("SELECT current_database()").query(String.class).single();
        if (!DATABASE.equals(database)) {
            throw new IllegalStateException("Demo mode works only with the database " + DATABASE
                    + ", but this is " + database + ". No entries were added.");
        }
        if (users.isEmpty()) {
            userService.createFirstAdmin(USERNAME, PASSWORD);
            userService.createUser("second.user", PASSWORD);
            addYear(users.findByUsername(USERNAME).orElseThrow());
        }
        log.info("Demo mode: sign in as {} with the password {}", USERNAME, PASSWORD);
    }

    private void addYear(UserAccount user) {
        Map<String, Long> categoryIds = categories.findAll(user.id()).stream()
                .collect(Collectors.toMap(Category::name, Category::id));
        LocalDate today = LocalDate.now();
        LocalDate firstMonth = today.withDayOfMonth(1).minusMonths(11);
        // The same seed gives the same entries every time
        Random random = new Random(7);

        incomeService.create(user.id(), firstMonth, "Salary", new BigDecimal("52000"), IncomeKind.INCOME, true);
        for (LocalDate day = firstMonth; !day.isAfter(today); day = day.plusDays(1)) {
            for (Spending spending : DAILY) {
                if (random.nextInt(100) < spending.chance()) {
                    int amount = random.nextInt(spending.least(), spending.most());
                    boolean cash = spending.category().equals("ATM withdrawal");
                    addExpense(user, categoryIds, day, spending.description(), spending.category(),
                            cash ? amount / 100 * 100 : amount);
                }
            }
            switch (day.getDayOfMonth()) {
                case 3 -> addExpense(user, categoryIds, day, "House rent", "Rent", 14000);
                case 8 -> addExpense(user, categoryIds, day, "Electricity", "Bills", random.nextInt(700, 1900));
                case 12 -> addExpense(user, categoryIds, day, "Mobile and internet", "Bills", 899);
                case 20 -> incomes.insert(user.id(), day, "Share of dinner from a friend",
                        new BigDecimal(random.nextInt(200, 1500)), IncomeKind.CREDIT, null);
                default -> {
                    // Nothing regular on other days
                }
            }
        }
    }

    private void addExpense(UserAccount user, Map<String, Long> categoryIds, LocalDate day, String description,
            String category, int amount) {
        expenses.insert(user.id(),
                new ExpenseInput(day, description, new BigDecimal(amount), categoryIds.get(category)));
    }
}
