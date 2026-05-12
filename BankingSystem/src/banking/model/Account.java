package banking.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Abstract base class representing a bank account.
 * Uses ReentrantLock for thread-safe deposit/withdrawal operations.
 */
public abstract class Account {

    private final String accountNumber;
    private final String accountHolderName;
    private double balance;
    private final LocalDateTime createdAt;
    private final List<Transaction> transactionHistory;
    private final ReentrantLock lock = new ReentrantLock();

    public Account(String accountNumber, String accountHolderName, double initialDeposit) {
        this.accountNumber    = accountNumber;
        this.accountHolderName = accountHolderName;
        this.balance          = initialDeposit;
        this.createdAt        = LocalDateTime.now();
        this.transactionHistory = new ArrayList<>();

        if (initialDeposit > 0) {
            transactionHistory.add(new Transaction(
                TransactionType.DEPOSIT, initialDeposit, balance, "Initial deposit"
            ));
        }
    }

    // ── Abstract methods ─────────────────────────────────────────────────────

    /** Minimum balance required for this account type. */
    public abstract double getMinimumBalance();

    /** Account type label (e.g., "Savings", "Current"). */
    public abstract String getAccountType();

    // ── Core operations ──────────────────────────────────────────────────────

    public boolean deposit(double amount, String note) {
        if (amount <= 0) return false;
        lock.lock();
        try {
            balance += amount;
            transactionHistory.add(new Transaction(
                TransactionType.DEPOSIT, amount, balance, note
            ));
            return true;
        } finally {
            lock.unlock();
        }
    }

    public boolean withdraw(double amount, String note) {
        if (amount <= 0) return false;
        lock.lock();
        try {
            if (balance - amount < getMinimumBalance()) return false;
            balance -= amount;
            transactionHistory.add(new Transaction(
                TransactionType.WITHDRAWAL, amount, balance, note
            ));
            return true;
        } finally {
            lock.unlock();
        }
    }

    public boolean transfer(Account target, double amount) {
        // Lock both accounts in a consistent order to prevent deadlock
        Account first  = this.accountNumber.compareTo(target.accountNumber) < 0 ? this : target;
        Account second = first == this ? target : this;

        first.lock.lock();
        second.lock.lock();
        try {
            if (this.balance - amount < this.getMinimumBalance()) return false;
            this.balance -= amount;
            target.balance += amount;

            String note = "Transfer to/from " + target.accountNumber;
            this.transactionHistory.add(new Transaction(
                TransactionType.TRANSFER_OUT, amount, this.balance, "Transfer → " + target.accountNumber
            ));
            target.transactionHistory.add(new Transaction(
                TransactionType.TRANSFER_IN, amount, target.balance, "Transfer ← " + this.accountNumber
            ));
            return true;
        } finally {
            second.lock.unlock();
            first.lock.unlock();
        }
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getAccountNumber()     { return accountNumber; }
    public String getAccountHolderName() { return accountHolderName; }
    public double getBalance()           { return balance; }
    public LocalDateTime getCreatedAt()  { return createdAt; }

    public List<Transaction> getTransactionHistory() {
        return Collections.unmodifiableList(transactionHistory);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | %s | Balance: ₹%.2f",
            getAccountType(), accountNumber, accountHolderName, balance);
    }
}
