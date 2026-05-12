import banking.db.DatabaseManager;
import banking.service.BankingService;
import banking.ui.ConsoleUI;

/**
 * NexusBank — Banking System
 * Entry point. Initialises DB (optional), wires up service, starts UI.
 *
 * Run:
 *   javac -cp .:mysql-connector-j-*.jar -d out src/**\/*.java src/*.java
 *   java  -cp out:mysql-connector-j-*.jar Main
 *
 * Without MySQL:
 *   java  -cp out Main   (runs in memory-only mode)
 */
public class Main {
    public static void main(String[] args) {
        DatabaseManager db = new DatabaseManager();

        // Try to connect to MySQL; gracefully fall back to memory-only
        try {
            db.connect();
        } catch (Exception e) {
            System.out.println("[DB] MySQL unavailable — running in memory-only mode.");
            System.out.println("[DB] Reason: " + e.getMessage());
        }

        BankingService service = new BankingService(db);
        new ConsoleUI(service).start();
    }
}
