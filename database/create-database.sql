-- Run once in psql, connected to your LOCAL PostgreSQL as the postgres user.
-- It asks you to choose a password for the app's own database user.
CREATE ROLE ak_finance_app LOGIN;
\password ak_finance_app
CREATE DATABASE ak_finance_tracker OWNER ak_finance_app;
