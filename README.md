# AK finance tracker

A web app for tracking personal income and expenses. Upload a bank statement, check the transactions it finds, and see where the money went by day, month, quarter or year.

Built with Java 21, Spring Boot, PostgreSQL, React and TypeScript. It runs entirely on one computer.

![Dashboard for a year, with income and expenses by month](docs/images/dashboard-year.png)

![Login page](docs/images/login.png)

All names and amounts in the screenshots are invented.

## Features

- **Dashboard:** income, expenses and balance for any day, month, quarter or year, with charts and a split by category.
- **Statement upload:** reads Federal Bank statements from a PDF or a sharp screenshot, suggests a category for each row and spots rows that are already saved.
- **Expenses and income:** entries can also be typed in, and monthly income is added by itself.
- **Accounts:** a login page, and one admin who creates users, resets passwords and switches accounts off.
- **Privacy:** each user sees only their own records. Statement files are read on this computer and never stored.

| Check a statement before saving | Dashboard for a month |
| --- | --- |
| ![List of transactions read from a statement](docs/images/upload.png) | ![Dashboard for a month](docs/images/dashboard-month.png) |
| **Expenses** | **Users** |
| ![List of expenses](docs/images/expenses.png) | ![List of users](docs/images/users.png) |

## How it is built

```mermaid
flowchart LR
  B[React in the browser] -->|JSON, session cookie| S[Spring Boot]
  S --> P[(PostgreSQL)]
  S --> R[Statement reader: PDFBox and Tesseract]
```

| Part | Choice |
| --- | --- |
| Backend | Java 21, Spring Boot 4, Spring Security, plain SQL through JdbcClient |
| Database | PostgreSQL, with Flyway creating and updating the tables |
| Frontend | React 19, TypeScript, Vite, and charts drawn as SVG without a chart library |
| Statement reader | PDFBox for PDF text, Tesseract for screenshots |

Some details worth a look:

- **Checking what was read.** Every bank statement has a running balance. `StatementParser` uses it to check each amount and marks rows that do not add up, so that reading mistakes are seen before anything is saved.
- **Finding the table.** `ScreenshotReader` finds the lines of the table in the picture first and then reads it cell by cell.
- **Security.** Passwords are stored as BCrypt hashes, changes need a CSRF token, and switching off an account ends its sessions at once.
- **Separate records.** Every query is limited to the signed-in user, and a test checks this against a real database.

## Folders

| Folder | Contents |
| --- | --- |
| `backend` | Spring Boot application (Maven) |
| `frontend` | React application |
| `database` | Scripts that create the local databases |
| `docs` | Screenshots and an invented sample statement |

## First-time setup on Windows

The app uses only a PostgreSQL installed on this computer. Do not point it at any other server.

Use a current Apache NetBeans with JDK 21. NetBeans 8.2 is too old to build this project.

1. Install PostgreSQL 18 (64-bit) from https://www.postgresql.org/download/windows/. Keep port 5432 and remember the `postgres` password you choose. Stack Builder is not needed.
2. Install the LTS version of Node.js from https://nodejs.org/.
3. Open Command Prompt in this folder and create the database:

   ```
   "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -U postgres -f database\create-database.sql
   ```

   Enter the `postgres` password, then choose a new password for the app's own user and type it twice.
4. In `backend`, copy `application-local.properties.example` to `application-local.properties` and replace `CHANGE_ME` with the app user's password.

If the installer offers a port other than 5432, another PostgreSQL is already on this computer. Stop and check before continuing.

## Run

1. In NetBeans, choose File > Open Project, select the `backend` folder and run it. Wait for "Started FinanceTrackerApplication".
2. Open Command Prompt in `frontend` and run:

   ```
   npm install
   npm run dev
   ```

   `npm install` is needed the first time and after each update.
3. Open http://127.0.0.1:5173. The first time, the page asks you to create the admin account.

To check the database connection, open http://127.0.0.1:5173/api/status. It should say `"databaseConnected":true`.

## Demo with invented data

The demo shows the app with a year of invented entries. It uses its own database, `ak_finance_demo`, and refuses to start with any other, so it never touches your own data.

1. Create the demo database once, after the first-time setup:

   ```
   "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -U postgres -f database\create-demo-database.sql
   ```
2. Stop the backend if it is running. In NetBeans, right-click the project, choose Properties > Run, and enter `-Dspring.profiles.active=demo` in VM Options.
3. Run the backend and the frontend as usual. Sign in as `demo` with the password `demo-password`.
4. To try an upload, use `docs/sample-statement.pdf`.

The top of the page says "Demo with invented data" while the demo is on. To go back to your own data, clear VM Options and run the backend again.

## Accounts

- There is exactly one admin, created the first time the app is opened. Keep that password safe: the app has no "forgot password" page.
- The admin creates users, resets their passwords and switches accounts off or on. There is no public sign-up.
- The admin sets a temporary password. Users must replace it when they first sign in.
- Switching an account off or resetting its password signs that user out immediately.
- Restarting the backend signs everyone out.

## Expenses and income

- Every user has their own expenses, income and categories. Nobody else can see them in the app, including the admin.
- A category can be deleted only when no expense uses it.
- Income marked as monthly is added again on the same day each month. Shorter months use their last day. The entries appear the next time the Dashboard or Income page is opened.
- Changing a monthly income affects only the coming months. Stopping it keeps the income already added.
- Money from other people is an "Additional credit". It counts in the balance, but not as income.

## Upload a statement

- Upload a Federal Bank statement as a PDF, PNG or JPG. The PDF is the best choice, because its text is read exactly.
- Nothing is saved until you have checked the list and pressed Save. Rows that look already saved are not ticked.
- Each amount is checked against the running balance. Dates and amounts that may be wrong are marked.
- Withdrawals become expenses and ATM withdrawals get their own category. Salary and interest become income. Other deposits become additional credits. You can change any of this in the list.
- If you save an ATM withdrawal and also type in what you bought with that cash, it counts twice.
- The file is read on this computer, is not sent anywhere and is not kept.

### Screenshot reader

Screenshots need large, sharp text. A picture of a whole month sent through a chat app is usually too small, and the app then asks for the PDF.

The reader needs the Microsoft Visual C++ Redistributable (x64), which many computers already have. If the app says that the screenshot reader could not start, install it from https://aka.ms/vs/17/release/vc_redist.x64.exe and restart the backend. PDF statements work without it.

## Dashboard

- Shows income, additional credits, expenses and balance for a day, month, quarter or year. Quarters and years start in January.
- The month view charts expenses by day. The quarter and year views compare income and expenses by month.
- Expenses are also split by category. Every chart can be shown as a table.

## Update to a new version

1. Stop the backend and the frontend.
2. Extract the new zip over this folder and replace the files. `application-local.properties` is kept.
3. Run the backend in NetBeans. It updates the database tables by itself and keeps your data.
4. In `frontend`, run `npm install`, then `npm run dev`. Do not skip `npm install`: a new version can need new packages.

## Tests

- **Backend:** in NetBeans, right-click the project and choose Test. The tests cover the statement reader, login rules, period dates and monthly income.
- **Database:** three more tests need a real PostgreSQL and are skipped without one. To include them, create an empty database `ak_finance_test` owned by `ak_finance_app`, and set the environment variable `TEST_DATABASE_PASSWORD` to that user's password. They undo their own entries.
- **Frontend:** in `frontend`, run `npm test`.
