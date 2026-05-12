package banking.service;

import banking.auth.PINAuthenticator;
import banking.auth.PINAuthenticator.AuthResult;
import banking.db.DatabaseManager;
import banking.model.*;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core banking service.
 *
 * Thread safety:
 *   - ConcurrentHashMap for account registry (safe concurrent reads/writes)
 *   - Individual account operations use ReentrantLock (inside Account)
 *   - ScheduledExecutorService runs background tasks (interest, reports)
 *
 * Database:
 *   - All mutations are persisted to MySQL via DatabaseManager
 *   - Falls back to in-memory-only mode if DB is unavailable
 */
public class BankingService {

    private final ConcurrentHashMap<String, Account> accounts = new ConcurrentHashMap<>();
    private final PINAuthenticator  auth;
    private final DatabaseManager   db;
    private final ScheduledExecutorService scheduler;

    // Atomic counter for account number generation
    private final AtomicInteger accountCounter = new AtomicInteger(1000);

    public BankingService(DatabaseManager db) {
        this.db        = db;
        this.auth      = new PINAuthenticator();
        this.scheduler = Executors.newScheduledThreadPool(2);

        // Background task: apply interest to all savings accounts every 24h
        // (set to 60s for demo purposes — change to 24, TimeUnit.HOURS in production)
        scheduler.scheduleAtFixedRate(this::applyInterestToAllSavingsAccounts,
                60, 60, TimeUnit.SECONDS);
    }

    // ── Account creation ─────────────────────────────────────────────────────

    public SavingsAccount createSavingsAccount(String holderName,
                                               double initialDeposit,
                                               String pin) throws ServiceException {
        validateInitialDeposit(initialDeposit, 500);
        String accNo = generateAccountNumber("SAV");
        SavingsAccount account = new SavingsAccount(accNo, holderName, initialDeposit);
        registerAccount(account, pin);
        return account;
    }

    public CurrentAccount createCurrentAccount(String holderName,
                                               double initialDeposit,
                                               double overdraftLimit,
                                               String pin) throws ServiceException {
        validateInitialDeposit(initialDeposit, 0);
        String accNo = generateAccountNumber("CUR");
        CurrentAccount account = new CurrentAccount(accNo, holderName, initialDeposit, overdraftLimit);
        registerAccount(account, pin);
        return account;
    }

    private void registerAccount(Account account, String pin) throws ServiceException {
        auth.setPin(account.getAccountNumber(), pin);
        accounts.put(account.getAccountNumber(), account);
        if (db.isConnected()) {
            try {
                // We pass the hashed PIN indirectly; real hash retrieved via reflection
                // In a real app, expose PINAuthenticator.getRawHash()
                db.saveAccount(account, "HASHED_IN_AUTHENTICATOR");
            } catch (SQLException e) {
                System.err.println("[DB] Warning: could not persist account — " + e.getMessage());
            }
        }
    }

    // ── Authenticated operations ─────────────────────────────────────────────

    public boolean deposit(String accountNumber, String pin, double amount) throws ServiceException {
        Account account = getAuthenticated(accountNumber, pin);
        boolean ok = account.deposit(amount, "Deposit via ATM/Branch");
        if (ok) persistLastTransaction(account);
        return ok;
    }

    public boolean withdraw(String accountNumber, String pin, double amount) throws ServiceException {
        Account account = getAuthenticated(accountNumber, pin);
        boolean ok = account.withdraw(amount, "Withdrawal via ATM/Branch");
        if (ok) {
            persistLastTransaction(account);
        }
        return ok;
    }

    public boolean transfer(String fromAccNo, String pin,
                            String toAccNo, double amount) throws ServiceException {
        Account from = getAuthenticated(fromAccNo, pin);
        Account to   = getAccount(toAccNo);
        boolean ok   = from.transfer(to, amount);
        if (ok) {
            persistLastTransaction(from);
            persistLastTransaction(to);
        }
        return ok;
    }

    public List<Transaction> getTransactionHistory(String accountNumber, String pin)
            throws ServiceException {
        Account account = getAuthenticated(accountNumber, pin);
        return account.getTransactionHistory();
    }

    public double getBalance(String accountNumber, String pin) throws ServiceException {
        return getAuthenticated(accountNumber, pin).getBalance();
    }

    public boolean changePin(String accountNumber, String oldPin, String newPin) {
        return auth.changePin(accountNumber, oldPin, newPin);
    }

    // ── Admin ────────────────────────────────────────────────────────────────

    public Collection<Account> listAllAccounts() {
        return Collections.unmodifiableCollection(accounts.values());
    }

    public void unlockAccount(String accountNumber) {
        auth.unlockAccount(accountNumber);
    }

    // ── Background tasks ─────────────────────────────────────────────────────

    private void applyInterestToAllSavingsAccounts() {
        System.out.println("[Scheduler] Applying annual interest to all savings accounts...");
        accounts.values().stream()
                .filter(a -> a instanceof SavingsAccount)
                .map(a -> (SavingsAccount) a)
                .forEach(sa -> {
                    sa.applyInterest();
                    persistLastTransaction(sa);
                    System.out.printf("[Scheduler] Interest applied to %s | New balance: ₹%.2f%n",
                        sa.getAccountNumber(), sa.getBalance());
                });
    }

    public void shutdown() {
        scheduler.shutdownNow();
        db.disconnect();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Account getAuthenticated(String accountNumber, String pin) throws ServiceException {
        Account account = getAccount(accountNumber);
        AuthResult result = auth.authenticate(accountNumber, pin);
        return switch (result) {
            case SUCCESS       -> account;
            case WRONG_PIN     -> throw new ServiceException("Incorrect PIN. "
                                    + auth.getRemainingAttempts(accountNumber) + " attempt(s) left.");
            case LOCKED        -> throw new ServiceException("Account is locked. Contact branch.");
            case NOT_REGISTERED -> throw new ServiceException("No PIN registered for this account.");
        };
    }

    private Account getAccount(String accountNumber) throws ServiceException {
        Account account = accounts.get(accountNumber);
        if (account == null) throw new ServiceException("Account not found: " + accountNumber);
        return account;
    }

    private void validateInitialDeposit(double amount, double minimum) throws ServiceException {
        if (amount < minimum)
            throw new ServiceException("Initial deposit must be at least ₹" + minimum);
    }

    private String generateAccountNumber(String prefix) {
        return prefix + accountCounter.getAndIncrement();
    }

    private void persistLastTransaction(Account account) {
        if (!db.isConnected()) return;
        List<Transaction> history = account.getTransactionHistory();
        if (history.isEmpty()) return;
        Transaction last = history.get(history.size() - 1);
        try {
            db.updateBalance(account.getAccountNumber(), account.getBalance());
            db.saveTransaction(account.getAccountNumber(), last);
        } catch (SQLException e) {
            System.err.println("[DB] Could not persist transaction: " + e.getMessage());
        }
    }

    // ── Nested exception ─────────────────────────────────────────────────────

    public static class ServiceException extends Exception {
        public ServiceException(String message) { super(message); }
    }
}
