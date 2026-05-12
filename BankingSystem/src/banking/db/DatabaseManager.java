package banking.db;

import banking.model.*;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles all MySQL database operations via JDBC.
 *
 * Schema (auto-created on first run):
 *   accounts     — stores account metadata + hashed PIN
 *   transactions — stores every transaction linked to an account
 *
 * Connection string uses environment variables for security.
 * Set: DB_URL, DB_USER, DB_PASS  (defaults provided for local dev).
 */
public class DatabaseManager {

    private static final String URL  = System.getenv().getOrDefault(
            "DB_URL", "jdbc:mysql://localhost:3306/banking_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    private static final String USER = System.getenv().getOrDefault("DB_USER", "root");
    private static final String PASS = System.getenv().getOrDefault("DB_PASS", "root");

    private Connection conn;

    public void connect() throws SQLException {
        conn = DriverManager.getConnection(URL, USER, PASS);
        conn.setAutoCommit(true);
        createTablesIfAbsent();
        System.out.println("[DB] Connected to MySQL successfully.");
    }

    public void disconnect() {
        try { if (conn != null && !conn.isClosed()) conn.close(); }
        catch (SQLException ignored) {}
    }

    // ── DDL ──────────────────────────────────────────────────────────────────

    private void createTablesIfAbsent() throws SQLException {
        String accounts = """
            CREATE TABLE IF NOT EXISTS accounts (
                account_number  VARCHAR(12)  PRIMARY KEY,
                holder_name     VARCHAR(100) NOT NULL,
                account_type    VARCHAR(20)  NOT NULL,
                balance         DOUBLE       NOT NULL DEFAULT 0,
                pin_hash        VARCHAR(64)  NOT NULL,
                is_locked       BOOLEAN      NOT NULL DEFAULT FALSE,
                overdraft_limit DOUBLE       NOT NULL DEFAULT 0,
                created_at      DATETIME     NOT NULL
            )
            """;

        String transactions = """
            CREATE TABLE IF NOT EXISTS transactions (
                transaction_id  VARCHAR(8)   PRIMARY KEY,
                account_number  VARCHAR(12)  NOT NULL,
                type            VARCHAR(20)  NOT NULL,
                amount          DOUBLE       NOT NULL,
                balance_after   DOUBLE       NOT NULL,
                note            VARCHAR(200),
                timestamp       DATETIME     NOT NULL,
                FOREIGN KEY (account_number) REFERENCES accounts(account_number)
            )
            """;

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(accounts);
            stmt.execute(transactions);
        }
    }

    // ── Account CRUD ─────────────────────────────────────────────────────────

    public void saveAccount(Account account, String pinHash) throws SQLException {
        String sql = """
            INSERT INTO accounts
                (account_number, holder_name, account_type, balance, pin_hash,
                 is_locked, overdraft_limit, created_at)
            VALUES (?, ?, ?, ?, ?, FALSE, ?, ?)
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            double overdraft = (account instanceof CurrentAccount ca) ? ca.getOverdraftLimit() : 0;
            ps.setString(1, account.getAccountNumber());
            ps.setString(2, account.getAccountHolderName());
            ps.setString(3, account.getAccountType());
            ps.setDouble(4, account.getBalance());
            ps.setString(5, pinHash);
            ps.setDouble(6, overdraft);
            ps.setTimestamp(7, Timestamp.valueOf(account.getCreatedAt()));
            ps.executeUpdate();
        }
    }

    public void updateBalance(String accountNumber, double newBalance) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE accounts SET balance = ? WHERE account_number = ?")) {
            ps.setDouble(1, newBalance);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
        }
    }

    public void updateLockStatus(String accountNumber, boolean locked) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE accounts SET is_locked = ? WHERE account_number = ?")) {
            ps.setBoolean(1, locked);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
        }
    }

    public ResultSet fetchAllAccounts() throws SQLException {
        return conn.createStatement().executeQuery("SELECT * FROM accounts");
    }

    public ResultSet fetchAccountByNumber(String accountNumber) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM accounts WHERE account_number = ?");
        ps.setString(1, accountNumber);
        return ps.executeQuery();
    }

    // ── Transaction CRUD ─────────────────────────────────────────────────────

    public void saveTransaction(String accountNumber, Transaction t) throws SQLException {
        String sql = """
            INSERT INTO transactions
                (transaction_id, account_number, type, amount, balance_after, note, timestamp)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, t.getTransactionId());
            ps.setString(2, accountNumber);
            ps.setString(3, t.getType().name());
            ps.setDouble(4, t.getAmount());
            ps.setDouble(5, t.getBalanceAfter());
            ps.setString(6, t.getNote());
            ps.setTimestamp(7, Timestamp.valueOf(t.getTimestamp()));
            ps.executeUpdate();
        }
    }

    public List<Transaction> fetchTransactions(String accountNumber) throws SQLException {
        String sql = """
            SELECT * FROM transactions WHERE account_number = ?
            ORDER BY timestamp DESC LIMIT 20
            """;
        List<Transaction> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Transaction t = new Transaction(
                        TransactionType.valueOf(rs.getString("type")),
                        rs.getDouble("amount"),
                        rs.getDouble("balance_after"),
                        rs.getString("note")
                );
                list.add(t);
            }
        }
        return list;
    }

    public boolean isConnected() {
        try { return conn != null && !conn.isClosed(); }
        catch (SQLException e) { return false; }
    }
}