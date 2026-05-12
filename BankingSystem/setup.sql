-- NexusBank Database Setup
-- Run this in MySQL before starting the application

CREATE DATABASE IF NOT EXISTS banking_db;
USE banking_db;

-- Accounts table
CREATE TABLE IF NOT EXISTS accounts (
    account_number  VARCHAR(12)   PRIMARY KEY,
    holder_name     VARCHAR(100)  NOT NULL,
    account_type    VARCHAR(20)   NOT NULL,
    balance         DOUBLE        NOT NULL DEFAULT 0,
    pin_hash        VARCHAR(64)   NOT NULL,
    is_locked       BOOLEAN       NOT NULL DEFAULT FALSE,
    overdraft_limit DOUBLE        NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL
);

-- Transactions table
CREATE TABLE IF NOT EXISTS transactions (
    transaction_id  VARCHAR(8)    PRIMARY KEY,
    account_number  VARCHAR(12)   NOT NULL,
    type            VARCHAR(20)   NOT NULL,        -- DEPOSIT | WITHDRAWAL | TRANSFER_IN | TRANSFER_OUT
    amount          DOUBLE        NOT NULL,
    balance_after   DOUBLE        NOT NULL,
    note            VARCHAR(200),
    timestamp       DATETIME      NOT NULL,
    FOREIGN KEY (account_number) REFERENCES accounts(account_number) ON DELETE CASCADE
);

-- Index for fast transaction lookup
CREATE INDEX IF NOT EXISTS idx_txn_account ON transactions(account_number);
CREATE INDEX IF NOT EXISTS idx_txn_timestamp ON transactions(timestamp);

-- Verify
SHOW TABLES;
DESCRIBE accounts;
DESCRIBE transactions;
