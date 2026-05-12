package banking.ui;

import banking.db.DatabaseManager;
import banking.model.*;
import banking.service.BankingService;
import banking.service.BankingService.ServiceException;

import java.util.List;
import java.util.Scanner;

/**
 * Text-based console UI for the Banking System.
 * Drives the BankingService; handles all user I/O.
 */
public class ConsoleUI {

    private final BankingService service;
    private final Scanner        scanner = new Scanner(System.in);

    public ConsoleUI(BankingService service) {
        this.service = service;
    }

    // ── Entry ─────────────────────────────────────────────────────────────────

    public void start() {
        banner();
        boolean running = true;
        while (running) {
            printMainMenu();
            String choice = prompt("Enter choice");
            running = handleMainMenu(choice);
        }
        service.shutdown();
        System.out.println("\n✦ Thank you for using NexusBank. Goodbye! ✦");
    }

    // ── Menus ─────────────────────────────────────────────────────────────────

    private boolean handleMainMenu(String choice) {
        return switch (choice) {
            case "1" -> { openAccount(); yield true; }
            case "2" -> { accountMenu(); yield true; }
            case "3" -> { adminMenu(); yield true; }
            case "0" -> false;
            default  -> { System.out.println("  ✗ Invalid option."); yield true; }
        };
    }

    private void accountMenu() {
        String accNo = prompt("Account Number");
        String pin   = promptSecret("PIN");

        boolean active = true;
        while (active) {
            printAccountMenu();
            String choice = prompt("Enter choice");
            active = handleAccountMenu(accNo, pin, choice);
        }
    }

    private boolean handleAccountMenu(String accNo, String pin, String choice) {
        return switch (choice) {
            case "1" -> { showBalance(accNo, pin);      yield true; }
            case "2" -> { deposit(accNo, pin);          yield true; }
            case "3" -> { withdraw(accNo, pin);         yield true; }
            case "4" -> { transfer(accNo, pin);         yield true; }
            case "5" -> { showHistory(accNo, pin);      yield true; }
            case "6" -> { changePin(accNo, pin);        yield false; }  // force re-login
            case "0" -> false;
            default  -> { System.out.println("  ✗ Invalid option."); yield true; }
        };
    }

    // ── Operations ────────────────────────────────────────────────────────────

    private void openAccount() {
        System.out.println("\n  ── Open New Account ──");
        System.out.println("  1. Savings Account");
        System.out.println("  2. Current Account");
        String type = prompt("Type");

        String name = prompt("Full Name");
        double init  = promptAmount("Initial Deposit");
        String pin   = promptSecret("Set PIN (4-6 digits)");

        try {
            Account account;
            if (type.equals("1")) {
                account = service.createSavingsAccount(name, init, pin);
            } else {
                double od = promptAmount("Overdraft Limit");
                account   = service.createCurrentAccount(name, init, od, pin);
            }
            success("Account created! → " + account.getAccountNumber());
            System.out.println("  Please note your account number carefully.");
        } catch (ServiceException e) {
            error(e.getMessage());
        }
    }

    private void showBalance(String accNo, String pin) {
        try {
            double bal = service.getBalance(accNo, pin);
            System.out.printf("%n  ✦ Balance: ₹%.2f%n", bal);
        } catch (ServiceException e) { error(e.getMessage()); }
    }

    private void deposit(String accNo, String pin) {
        double amount = promptAmount("Amount to Deposit");
        try {
            boolean ok = service.deposit(accNo, pin, amount);
            if (ok) success("Deposited ₹" + amount);
            else    error("Deposit failed.");
        } catch (ServiceException e) { error(e.getMessage()); }
    }

    private void withdraw(String accNo, String pin) {
        double amount = promptAmount("Amount to Withdraw");
        try {
            boolean ok = service.withdraw(accNo, pin, amount);
            if (ok) success("Withdrawn ₹" + amount);
            else    error("Insufficient balance or below minimum balance.");
        } catch (ServiceException e) { error(e.getMessage()); }
    }

    private void transfer(String accNo, String pin) {
        String target = prompt("Recipient Account Number");
        double amount = promptAmount("Transfer Amount");
        try {
            boolean ok = service.transfer(accNo, pin, target, amount);
            if (ok) success("Transferred ₹" + amount + " → " + target);
            else    error("Transfer failed — check balance.");
        } catch (ServiceException e) { error(e.getMessage()); }
    }

    private void showHistory(String accNo, String pin) {
        try {
            List<Transaction> history = service.getTransactionHistory(accNo, pin);
            System.out.println("\n  ── Transaction History (latest first) ──");
            System.out.println("  " + "─".repeat(90));
            System.out.printf("  %-10s %-16s %-14s %-14s %-30s%n",
                "ID", "Type", "Amount", "Balance", "Note");
            System.out.println("  " + "─".repeat(90));

            List<Transaction> reversed = history.reversed();
            if (reversed.isEmpty()) {
                System.out.println("  No transactions found.");
            } else {
                for (Transaction t : reversed) {
                    System.out.println("  " + t);
                }
            }
            System.out.println("  " + "─".repeat(90));
        } catch (ServiceException e) { error(e.getMessage()); }
    }

    private void changePin(String accNo, String oldPin) {
        String newPin = promptSecret("New PIN");
        String conf   = promptSecret("Confirm New PIN");
        if (!newPin.equals(conf)) { error("PINs do not match."); return; }
        boolean ok = service.changePin(accNo, oldPin, newPin);
        if (ok) success("PIN changed. Please log in again.");
        else    error("Old PIN incorrect.");
    }

    private void adminMenu() {
        System.out.println("\n  ── Admin Panel ──");
        System.out.println("  1. View all accounts");
        System.out.println("  2. Unlock account");
        String choice = prompt("Choice");
        switch (choice) {
            case "1" -> service.listAllAccounts().forEach(a -> System.out.println("  " + a));
            case "2" -> {
                String accNo = prompt("Account Number to unlock");
                service.unlockAccount(accNo);
                success("Account " + accNo + " unlocked.");
            }
        }
    }

    // ── UI helpers ────────────────────────────────────────────────────────────

    private void banner() {
        System.out.println("""
            
            ╔══════════════════════════════════════════╗
            ║           N E X U S  B A N K            ║
            ║     Secure  ·  Fast  ·  Reliable        ║
            ╚══════════════════════════════════════════╝
            """);
    }

    private void printMainMenu() {
        System.out.println("""
            
              ┌─ MAIN MENU ─────────────────┐
              │  1. Open Account            │
              │  2. Account Operations      │
              │  3. Admin Panel             │
              │  0. Exit                    │
              └─────────────────────────────┘""");
    }

    private void printAccountMenu() {
        System.out.println("""
            
              ┌─ ACCOUNT MENU ──────────────┐
              │  1. Check Balance           │
              │  2. Deposit                 │
              │  3. Withdraw                │
              │  4. Transfer                │
              │  5. Transaction History     │
              │  6. Change PIN              │
              │  0. Logout                  │
              └─────────────────────────────┘""");
    }

    private String prompt(String label) {
        System.out.print("  → " + label + ": ");
        return scanner.nextLine().trim();
    }

    private String promptSecret(String label) {
        // Console.readPassword() hides input in real terminals
        if (System.console() != null) {
            char[] p = System.console().readPassword("  → " + label + ": ");
            return new String(p);
        }
        return prompt(label);  // fallback for IDEs
    }

    private double promptAmount(String label) {
        while (true) {
            try {
                return Double.parseDouble(prompt(label));
            } catch (NumberFormatException e) {
                System.out.println("  ✗ Please enter a valid number.");
            }
        }
    }

    private void success(String msg) { System.out.println("  ✔ " + msg); }
    private void error(String msg)   { System.out.println("  ✗ " + msg); }
}
