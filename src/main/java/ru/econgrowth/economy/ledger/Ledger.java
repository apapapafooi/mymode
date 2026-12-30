package ru.econgrowth.economy.ledger;

import ru.econgrowth.economy.money.Money;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * In-memory authoritative account ledger.
 *
 * <p>All methods are intended to run on the logical server thread.
 * Persistence is handled by the Minecraft adapter layer.</p>
 */
public final class Ledger {
    private final Map<AccountId, Money> balances = new HashMap<>();

    public void createAccount(AccountId accountId, Money openingBalance) {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(openingBalance, "openingBalance");
        if (balances.containsKey(accountId)) {
            throw new IllegalStateException("Account already exists: " + accountId.value());
        }
        balances.put(accountId, openingBalance);
    }

    public boolean hasAccount(AccountId accountId) {
        return balances.containsKey(Objects.requireNonNull(accountId, "accountId"));
    }

    public Money balanceOf(AccountId accountId) {
        Objects.requireNonNull(accountId, "accountId");
        Money balance = balances.get(accountId);
        if (balance == null) {
            throw new IllegalArgumentException("Unknown account: " + accountId.value());
        }
        return balance;
    }

    /**
     * Credits an account after the caller has validated the source transaction.
     * A zero credit is a no-op; arithmetic is checked before mutation.
     */
    public Money credit(AccountId accountId, Money amount) {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(amount, "amount");
        Money current = balanceOf(accountId);
        Money updated = current.plus(amount);
        balances.put(accountId, updated);
        return updated;
    }

    /**
     * Debits an account without introducing a destination account.
     * Returns false and leaves the balance unchanged when funds are insufficient.
     */
    public boolean debit(AccountId accountId, Money amount) {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(amount, "amount");
        Money current = balanceOf(accountId);
        if (amount.isZero()) {
            return true;
        }
        if (current.compareTo(amount) < 0) {
            return false;
        }
        Money updated = current.minus(amount);
        balances.put(accountId, updated);
        return true;
    }

    public TransferResult transfer(AccountId from, AccountId to, Money amount) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(amount, "amount");
        if (amount.isZero()) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Source and destination accounts must differ");
        }

        Money senderBalance = balances.get(from);
        Money recipientBalance = balances.get(to);
        if (senderBalance == null || recipientBalance == null) {
            return TransferResult.failed(
                    TransferResult.Status.ACCOUNT_NOT_FOUND, from, to, amount);
        }
        if (senderBalance.compareTo(amount) < 0) {
            return TransferResult.failed(
                    TransferResult.Status.INSUFFICIENT_FUNDS, from, to, amount);
        }

        Money newSenderBalance = senderBalance.minus(amount);
        Money newRecipientBalance = recipientBalance.plus(amount);
        balances.put(from, newSenderBalance);
        balances.put(to, newRecipientBalance);

        return TransferResult.success(
                from, to, amount, newSenderBalance, newRecipientBalance);
    }

    /** Immutable snapshot for persistence; callers cannot mutate the ledger through it. */
    public Map<AccountId, Money> snapshotBalances() {
        return Map.copyOf(balances);
    }

    /** Trusted persistence boundary. Never call with client-provided data. */
    public static Ledger fromSnapshot(Map<AccountId, Money> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        Ledger ledger = new Ledger();
        snapshot.forEach(ledger::createAccount);
        return ledger;
    }

    public int accountCount() {
        return balances.size();
    }
}
