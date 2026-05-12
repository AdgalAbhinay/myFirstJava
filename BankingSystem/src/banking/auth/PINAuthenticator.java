package banking.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

/**
 * Handles PIN-based authentication.
 * PINs are stored as SHA-256 hashes — never in plaintext.
 * Accounts are locked after 3 consecutive failed attempts.
 */
public class PINAuthenticator {

    private static final int MAX_ATTEMPTS = 3;

    // accountNumber → hashed PIN
    private final Map<String, String> pinStore      = new HashMap<>();
    // accountNumber → failed attempt count
    private final Map<String, Integer> failCounts   = new HashMap<>();
    // accountNumber → locked flag
    private final Map<String, Boolean>  lockedAccounts = new HashMap<>();

    public void setPin(String accountNumber, String pin) {
        pinStore.put(accountNumber, hash(pin));
        failCounts.put(accountNumber, 0);
        lockedAccounts.put(accountNumber, false);
    }

    /**
     * Validates PIN.
     * @return AuthResult indicating SUCCESS, WRONG_PIN, LOCKED, or NOT_REGISTERED
     */
    public AuthResult authenticate(String accountNumber, String pin) {
        if (!pinStore.containsKey(accountNumber)) return AuthResult.NOT_REGISTERED;
        if (lockedAccounts.getOrDefault(accountNumber, false)) return AuthResult.LOCKED;

        if (pinStore.get(accountNumber).equals(hash(pin))) {
            failCounts.put(accountNumber, 0);          // reset on success
            return AuthResult.SUCCESS;
        } else {
            int fails = failCounts.getOrDefault(accountNumber, 0) + 1;
            failCounts.put(accountNumber, fails);
            if (fails >= MAX_ATTEMPTS) {
                lockedAccounts.put(accountNumber, true);
                return AuthResult.LOCKED;
            }
            return AuthResult.WRONG_PIN;
        }
    }

    public boolean changePin(String accountNumber, String oldPin, String newPin) {
        if (authenticate(accountNumber, oldPin) != AuthResult.SUCCESS) return false;
        pinStore.put(accountNumber, hash(newPin));
        return true;
    }

    /** Admin unlock (e.g., after identity verification at a branch). */
    public void unlockAccount(String accountNumber) {
        lockedAccounts.put(accountNumber, false);
        failCounts.put(accountNumber, 0);
    }

    public boolean isLocked(String accountNumber) {
        return lockedAccounts.getOrDefault(accountNumber, false);
    }

    public int getRemainingAttempts(String accountNumber) {
        return MAX_ATTEMPTS - failCounts.getOrDefault(accountNumber, 0);
    }

    // ── Utility ──────────────────────────────────────────────────────────────

    private String hash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public enum AuthResult {
        SUCCESS, WRONG_PIN, LOCKED, NOT_REGISTERED
    }
}
