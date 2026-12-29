CREATE TABLE categories (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT      NOT NULL REFERENCES users (id),
    name    VARCHAR(40) NOT NULL,
    UNIQUE (id, user_id)
);
CREATE UNIQUE INDEX categories_name_per_user ON categories (user_id, lower(name));

-- Accounts created before this version get the starting categories here
INSERT INTO categories (user_id, name)
SELECT u.id, c.name
FROM users u
CROSS JOIN (VALUES ('Food'), ('Transport'), ('Rent'), ('Bills'), ('Shopping'),
                   ('Health'), ('Entertainment'), ('Other')) AS c (name);

CREATE TABLE expenses (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT         NOT NULL REFERENCES users (id),
    category_id BIGINT         NOT NULL,
    spent_on    DATE           NOT NULL,
    description VARCHAR(200)   NOT NULL,
    amount      NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    source      VARCHAR(10)    NOT NULL DEFAULT 'TYPED' CHECK (source IN ('TYPED', 'SCREENSHOT')),
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    -- An expense can only use a category of the same user
    FOREIGN KEY (category_id, user_id) REFERENCES categories (id, user_id)
);
CREATE INDEX expenses_by_user_and_date ON expenses (user_id, spent_on);
CREATE INDEX expenses_by_category ON expenses (category_id);

-- Income that comes back every month, such as a salary
CREATE TABLE repeating_incomes (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT         NOT NULL REFERENCES users (id),
    description  VARCHAR(200)   NOT NULL,
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    day_of_month INT            NOT NULL CHECK (day_of_month BETWEEN 1 AND 31),
    next_on      DATE           NOT NULL
);
CREATE INDEX repeating_incomes_by_user ON repeating_incomes (user_id);

CREATE TABLE incomes (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT         NOT NULL REFERENCES users (id),
    received_on DATE           NOT NULL,
    description VARCHAR(200)   NOT NULL,
    amount      NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX incomes_by_user_and_date ON incomes (user_id, received_on);
