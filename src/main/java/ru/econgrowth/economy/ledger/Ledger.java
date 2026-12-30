package ru.econgrowth.economy.ledger;

import ru.econgrowth.economy.money.Money;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * In-memory authoritative account ledger.
 *
 * Threading: all methods are intended to be called on the logical server
 * thread. This class is not independently thread-safe.
 *
 * Persistence, account ownership, authorization, issuance policy,
 * transaction history, and request idempotency belong to higher-level
 * services and are intentionally not implemented here.
 */
public final class Ledger {
    private final Map<AccountId, Money> balances = new HashMap<>();

    /**
     * Creates an account with an explicitly supplied opening balance.
     *
     * The opening balance is a controlled initialization/issuance boundary.
     * Do not expose this method directly to clients or player commands.
     */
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
     * Transfers funds atomically. No balance is changed unless all validation
     * and checked arithmetic succeed.
     */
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
                    TransferResult.Status.ACCOUNT_NOT_FOUND, from, to, amount
            );
        }
        if (senderBalance.compareTo(amount) < 0) {
            return TransferResult.failed(
                    TransferResult.Status.INSUFFICIENT_FUNDS, from, to, amount
            );
        }

        // Calculate both new balances before mutating either account.
        Money newSenderBalance = senderBalance.minus(amount);
        Money newRecipientBalance = recipientBalance.plus(amount);

        balances.put(from, newSenderBalance);
        balances.put(to, newRecipientBalance);

        return TransferResult.success(
                from, to, amount, newSenderBalance, newRecipientBalance
        );
    }

    public int accountCount() {
        return balances.size();
    }
}
