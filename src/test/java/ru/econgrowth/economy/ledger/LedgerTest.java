package ru.econgrowth.economy.ledger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    private Ledger ledger;
    private AccountId alice;
    private AccountId bob;

    @BeforeEach
    void setUp() {
        ledger = new Ledger();
        alice = new AccountId("player:alice");
        bob = new AccountId("player:bob");
        ledger.createAccount(alice, Money.of(100));
        ledger.createAccount(bob, Money.ZERO);
    }

    @Test
    void createsAccountsWithOpeningBalances() {
        assertEquals(2, ledger.accountCount());
        assertEquals(Money.of(100), ledger.balanceOf(alice));
        assertEquals(Money.ZERO, ledger.balanceOf(bob));
    }

    @Test
    void rejectsDuplicateAccounts() {
        assertThrows(IllegalStateException.class, () -> ledger.createAccount(alice, Money.ZERO));
    }

    @Test
    void transfersFundsAtomically() {
        TransferResult result = ledger.transfer(alice, bob, Money.of(35));
        assertEquals(TransferResult.Status.SUCCESS, result.status());
        assertEquals(Money.of(65), ledger.balanceOf(alice));
        assertEquals(Money.of(35), ledger.balanceOf(bob));
    }

    @Test
    void insufficientFundsDoNotChangeEitherAccount() {
        TransferResult result = ledger.transfer(alice, bob, Money.of(101));
        assertEquals(TransferResult.Status.INSUFFICIENT_FUNDS, result.status());
        assertEquals(Money.of(100), ledger.balanceOf(alice));
        assertEquals(Money.ZERO, ledger.balanceOf(bob));
    }

    @Test
    void missingAccountDoesNotChangeExistingAccount() {
        TransferResult result = ledger.transfer(alice, new AccountId("player:missing"), Money.of(10));
        assertEquals(TransferResult.Status.ACCOUNT_NOT_FOUND, result.status());
        assertEquals(Money.of(100), ledger.balanceOf(alice));
    }

    @Test
    void detectsRecipientOverflowBeforeChangingSender() {
        AccountId rich = new AccountId("system:rich");
        ledger.createAccount(rich, Money.of(Long.MAX_VALUE));
        assertThrows(ArithmeticException.class, () -> ledger.transfer(alice, rich, Money.of(1)));
        assertEquals(Money.of(100), ledger.balanceOf(alice));
        assertEquals(Money.of(Long.MAX_VALUE), ledger.balanceOf(rich));
    }

    @Test
    void rejectsZeroTransfers() {
        assertThrows(IllegalArgumentException.class, () -> ledger.transfer(alice, bob, Money.ZERO));
        assertEquals(Money.of(100), ledger.balanceOf(alice));
    }

    @Test
    void rejectsTransfersToSameAccount() {
        assertThrows(IllegalArgumentException.class, () -> ledger.transfer(alice, alice, Money.of(1)));
        assertEquals(Money.of(100), ledger.balanceOf(alice));
    }

    @Test
    void unknownBalanceLookupFailsClearly() {
        assertThrows(IllegalArgumentException.class, () -> ledger.balanceOf(new AccountId("missing")));
    }

    @Test
    void rejectsInvalidAccountIds() {
        assertThrows(IllegalArgumentException.class, () -> new AccountId(""));
        assertThrows(IllegalArgumentException.class, () -> new AccountId(" padded "));
    }

    @Test
    void debitIsAtomicAndNeverAllowsNegativeBalances() {
        assertTrue(ledger.debit(alice, Money.of(40)));
        assertEquals(Money.of(60), ledger.balanceOf(alice));
        assertFalse(ledger.debit(alice, Money.of(61)));
        assertEquals(Money.of(60), ledger.balanceOf(alice));
        assertTrue(ledger.debit(alice, Money.ZERO));
        assertEquals(Money.of(60), ledger.balanceOf(alice));
    }

    @Test
    void zeroDebitStillRequiresAnExistingAccount() {
        assertThrows(IllegalArgumentException.class,
                () -> ledger.debit(new AccountId("missing"), Money.ZERO));
    }

    @Test
    void restoresBalancesFromImmutableSnapshot() {
        Ledger restored = Ledger.fromSnapshot(ledger.snapshotBalances());
        assertEquals(Money.of(100), restored.balanceOf(alice));
        assertEquals(Money.ZERO, restored.balanceOf(bob));
        assertEquals(2, restored.accountCount());
    }

    @Test
    void snapshotCannotBeMutated() {
        assertThrows(UnsupportedOperationException.class,
                () -> ledger.snapshotBalances().put(new AccountId("x"), Money.ZERO));
    }

    @Test
    void restoredLedgerIsIndependentFromOriginal() {
        Ledger restored = Ledger.fromSnapshot(ledger.snapshotBalances());
        restored.transfer(alice, bob, Money.of(10));
        assertEquals(Money.of(100), ledger.balanceOf(alice));
        assertEquals(Money.of(90), restored.balanceOf(alice));
    }
}
