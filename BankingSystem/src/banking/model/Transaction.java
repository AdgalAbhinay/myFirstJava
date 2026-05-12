package banking.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Immutable record of a single banking transaction.
 */
public class Transaction {

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    private final String          transactionId;
    private final TransactionType type;
    private final double          amount;
    private final double          balanceAfter;
    private final String          note;
    private final LocalDateTime   timestamp;

    public Transaction(TransactionType type, double amount, double balanceAfter, String note) {
        this.transactionId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.type          = type;
        this.amount        = amount;
        this.balanceAfter  = balanceAfter;
        this.note          = note;
        this.timestamp     = LocalDateTime.now();
    }

    public String          getTransactionId() { return transactionId; }
    public TransactionType getType()          { return type; }
    public double          getAmount()        { return amount; }
    public double          getBalanceAfter()  { return balanceAfter; }
    public String          getNote()          { return note; }
    public LocalDateTime   getTimestamp()     { return timestamp; }

    @Override
    public String toString() {
        String sign = (type == TransactionType.DEPOSIT || type == TransactionType.TRANSFER_IN)
                      ? "+" : "-";
        return String.format("%-10s | %-15s | %s₹%-10.2f | Bal: ₹%-10.2f | %-30s | %s",
            transactionId, type, sign, amount, balanceAfter, note, timestamp.format(FMT));
    }
}
