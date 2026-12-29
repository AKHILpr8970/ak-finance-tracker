-- The bank's transaction number, known only for entries taken from a PDF statement
ALTER TABLE expenses ADD COLUMN bank_ref VARCHAR(20);
ALTER TABLE incomes ADD COLUMN bank_ref VARCHAR(20);

-- CREDIT is money received from other people. It counts in the balance, but not as income.
ALTER TABLE incomes ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'INCOME' CHECK (kind IN ('INCOME', 'CREDIT'));

-- Expenses read from a PDF or a picture
ALTER TABLE expenses DROP CONSTRAINT expenses_source_check;
UPDATE expenses SET source = 'STATEMENT' WHERE source = 'SCREENSHOT';
ALTER TABLE expenses ADD CONSTRAINT expenses_source_check CHECK (source IN ('TYPED', 'STATEMENT'));

INSERT INTO categories (user_id, name)
SELECT id, 'ATM withdrawal' FROM users
ON CONFLICT DO NOTHING;
