package banking.model;

/**
 * Current account — supports overdraft up to a set limit, no minimum balance.
 */
public class CurrentAccount extends Account {

    private final double overdraftLimit;

    public CurrentAccount(String accountNumber, String holderName,
                          double initialDeposit, double overdraftLimit) {
        super(accountNumber, holderName, initialDeposit);
        this.overdraftLimit = overdraftLimit;
    }

    /** Minimum balance is negative — allows going into overdraft. */
    @Override public double getMinimumBalance() { return -overdraftLimit; }
    @Override public String getAccountType()    { return "Current"; }

    public double getOverdraftLimit() { return overdraftLimit; }

    public double getAvailableBalance() {
        return getBalance() + overdraftLimit;
    }
}
