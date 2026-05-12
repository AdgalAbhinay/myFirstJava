package banking.model;

/**
 * Savings account — earns interest, minimum balance ₹500.
 */
public class SavingsAccount extends Account {

    private static final double MIN_BALANCE    = 500.0;
    private static final double INTEREST_RATE  = 0.04; // 4% per annum

    public SavingsAccount(String accountNumber, String holderName, double initialDeposit) {
        super(accountNumber, holderName, initialDeposit);
    }

    @Override public double getMinimumBalance() { return MIN_BALANCE; }
    @Override public String getAccountType()    { return "Savings"; }

    /**
     * Apply annual interest to the current balance.
     * Called by BankingService on a scheduled basis.
     */
    public void applyInterest() {
        double interest = getBalance() * INTEREST_RATE;
        deposit(interest, "Annual interest @ " + (INTEREST_RATE * 100) + "%");
    }

    public double getInterestRate() { return INTEREST_RATE; }
}
