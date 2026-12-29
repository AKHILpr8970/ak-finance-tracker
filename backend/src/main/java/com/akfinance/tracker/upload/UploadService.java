package com.akfinance.tracker.upload;

import com.akfinance.tracker.category.Category;
import com.akfinance.tracker.category.CategoryRepository;
import com.akfinance.tracker.common.Inputs;
import com.akfinance.tracker.expense.ExpenseInput;
import com.akfinance.tracker.expense.ExpenseRepository;
import com.akfinance.tracker.income.IncomeKind;
import com.akfinance.tracker.income.IncomeRepository;
import com.akfinance.tracker.income.IncomeService;
import com.akfinance.tracker.upload.ExistingEntries.Entry;
import com.akfinance.tracker.upload.StatementParser.Transaction;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Reads a statement and suggests entries. Nothing is saved until the user has checked them. */
@Service
public class UploadService {

    private static final Logger log = LoggerFactory.getLogger(UploadService.class);
    private static final long MAX_PIXELS = 60_000_000;
    private static final int MAX_ROWS = 5000;

    public enum Type {
        EXPENSE, INCOME, CREDIT
    }

    /** date and amount are null when they could not be read. */
    public record Suggestion(Type type, LocalDate date, String description, BigDecimal amount, Long categoryId,
            String bankRef, boolean checkDate, boolean checkAmount, boolean alreadySaved) {
    }

    /** hardToRead means that rows without a mark may be wrong too. */
    public record Preview(boolean hardToRead, List<Suggestion> rows) {
    }

    public record NewEntry(Type type, LocalDate date, String description, BigDecimal amount, Long categoryId,
            String bankRef) {
    }

    private final PdfReader pdfs;
    private final ScreenshotReader pictures;
    private final CategoryRepository categories;
    private final ExistingEntries existing;
    private final ExpenseRepository expenses;
    private final IncomeRepository incomes;
    private final IncomeService incomeService;

    public UploadService(PdfReader pdfs, ScreenshotReader pictures, CategoryRepository categories,
            ExistingEntries existing, ExpenseRepository expenses, IncomeRepository incomes,
            IncomeService incomeService) {
        this.pdfs = pdfs;
        this.pictures = pictures;
        this.categories = categories;
        this.existing = existing;
        this.expenses = expenses;
        this.incomes = incomes;
        this.incomeService = incomeService;
    }

    public Preview read(long userId, byte[] file, String password) {
        PdfReader.Result result = readRows(file, password == null ? "" : password);
        List<Transaction> transactions = StatementParser.parse(result.rows(), result.exact());
        if (transactions.isEmpty()) {
            throw Inputs.badRequest("No transactions were found. Upload a Federal Bank statement that shows "
                    + "the whole table, from the Date column to the DR/CR column.");
        }
        long marked = transactions.stream().filter(t -> t.checkDate() || t.checkAmount()).count();
        if (!result.exact() && marked * 2 > transactions.size()) {
            throw Inputs.badRequest("The text in this picture is too small or blurred to read reliably. "
                    + "Upload the PDF statement instead, or a larger screenshot.");
        }
        incomeService.addDueRepeating(userId);
        return new Preview(!result.exact() && marked * 10 > transactions.size(), suggest(userId, transactions));
    }

    private PdfReader.Result readRows(byte[] file, String password) {
        try {
            if (file.length > 4 && file[0] == '%' && file[1] == 'P' && file[2] == 'D' && file[3] == 'F') {
                return pdfs.read(file, password);
            }
            return new PdfReader.Result(pictures.read(picture(file)), false);
        } catch (InvalidPasswordException ex) {
            throw Inputs.badRequest(password.isEmpty()
                    ? "This PDF is protected. Enter its password and upload it again."
                    : "That is not the password of this PDF.");
        } catch (IOException ex) {
            throw Inputs.badRequest("This file could not be opened. Upload a PDF, PNG or JPG file.");
        } catch (LinkageError ex) {
            log.error("Tesseract could not start", ex);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "The screenshot reader could not start. Upload the PDF statement, or see "
                            + "\"Screenshot reader\" in README.md.");
        }
    }

    /** Checks the size first, because a small file can hold an enormous picture. */
    private static BufferedImage picture(byte[] file) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Not a picture");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw Inputs.badRequest("This picture is too large. Split it into smaller parts.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private List<Suggestion> suggest(long userId, List<Transaction> transactions) {
        List<Category> own = categories.findAll(userId);
        List<LocalDate> dates = transactions.stream().map(Transaction::date).filter(Objects::nonNull).sorted().toList();
        List<Entry> saved = dates.isEmpty() ? new ArrayList<>() : new ArrayList<>(existing.between(userId,
                dates.getFirst().withDayOfMonth(1), dates.getLast().plusMonths(1).withDayOfMonth(1).minusDays(1)));

        List<Suggestion> rows = new ArrayList<>();
        for (Transaction transaction : transactions) {
            Particulars text = Particulars.of(transaction.particulars());
            Type type = !transaction.moneyIn() ? Type.EXPENSE : text.earned() ? Type.INCOME : Type.CREDIT;
            String bankRef = transaction.tranId().matches("[A-Za-z0-9]{1,20}") ? transaction.tranId() : null;
            boolean alreadySaved = transaction.date() != null && transaction.amount() != null
                    && ExistingEntries.removeMatch(saved, new Entry(transaction.moneyIn(), type == Type.INCOME,
                            transaction.date(), text.description(), transaction.amount(), bankRef));
            rows.add(new Suggestion(type, transaction.date(), text.description(), transaction.amount(),
                    categoryId(own, text.category()), bankRef,
                    transaction.checkDate(), transaction.checkAmount(), alreadySaved));
        }
        return rows;
    }

    /** Null when the user has renamed or deleted the suggested category. They then choose one. */
    private static Long categoryId(List<Category> own, String name) {
        return own.stream().filter(c -> c.name().equalsIgnoreCase(name)).map(Category::id).findFirst().orElse(null);
    }

    /** Saves all entries, or none when one of them is not valid. */
    @Transactional
    public void save(long userId, List<NewEntry> entries) {
        if (entries.isEmpty() || entries.size() > MAX_ROWS) {
            throw Inputs.badRequest("Choose at least one row to save.");
        }
        for (int i = 0; i < entries.size(); i++) {
            try {
                saveOne(userId, entries.get(i));
            } catch (ResponseStatusException ex) {
                throw Inputs.badRequest("Row " + (i + 1) + " of the chosen rows: " + ex.getReason());
            }
        }
    }

    private void saveOne(long userId, NewEntry entry) {
        LocalDate date = Inputs.pastOrToday(entry.date());
        String description = Inputs.text(entry.description(), 200, "description");
        BigDecimal amount = Inputs.amount(entry.amount());
        String bankRef = entry.bankRef() == null ? null : Inputs.text(entry.bankRef(), 20, "transaction number");
        if (entry.type() == null) {
            throw Inputs.badRequest("Choose a type.");
        }
        if (entry.type() != Type.EXPENSE) {
            IncomeKind kind = entry.type() == Type.INCOME ? IncomeKind.INCOME : IncomeKind.CREDIT;
            incomes.insert(userId, date, description, amount, kind, bankRef);
            return;
        }
        if (entry.categoryId() == null || !categories.exists(userId, entry.categoryId())) {
            throw Inputs.badRequest("Choose a category.");
        }
        expenses.insertFromStatement(userId,
                new ExpenseInput(date, description, amount, entry.categoryId()), bankRef);
    }
}
