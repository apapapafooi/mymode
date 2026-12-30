package ru.econgrowth.economy.ledger;

import ru.econgrowth.economy.money.Money;

/**
 * Result of one atomic ledger transfer attempt.
 * Balances are included only for successful transfers.
 */
public record TransferResult(
        Status status,
        AccountId from,
        AccountId to,
        Money amount,
        Money senderBalanceAfter,
        Money recipientBalanceAfter
) {
    public enum Status {
        SUCCESS,
        ACCOUNT_NOT_FOUND,
        INSUFFICIENT_FUNDS
    }

    public boolean succeeded() {
        return status == Status.SUCCESS;
    }

    public static TransferResult failed(Status status, AccountId from, AccountId to, Money amount) {
        return new TransferResult(status, from, to, amount, null, null);
    }

    static TransferResult success(
            AccountId from,
            AccountId to,
            Money amount,
            Money senderBalanceAfter,
            Money recipientBalanceAfter
    ) {
        return new TransferResult(
                Status.SUCCESS, from, to, amount, senderBalanceAfter, recipientBalanceAfter
        );
    }
}
