package ru.econgrowth.economy.ledger;

/**
 * Stable identifier for an account inside the economic ledger.
 * Account ownership and permissions are resolved by higher-level services.
 */
public record AccountId(String value) {
    public AccountId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Account id must not be blank");
        }
        if (!value.equals(value.trim())) {
            throw new IllegalArgumentException("Account id must not have surrounding whitespace");
        }
    }
}
