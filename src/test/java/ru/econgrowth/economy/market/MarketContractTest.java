package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MarketContractTest {
    private static MarketPriceBook.Snapshot prices() {
        var goods = CoreGoodCatalog.catalog();
        var quotes = goods.all().stream()
                .map(good -> new MarketQuote(good.id(), Money.of(125), 10_000))
                .toList();
        return new MarketPriceBook(7, goods, quotes).snapshot();
    }

    @Test
    void dailyContractIsDeterministicAndUsesOnlyCatalogGoods() {
        UUID player = UUID.fromString("00000000-0000-0000-0000-000000000123");
        var first = MarketContract.generate(player, 42, prices());
        var second = MarketContract.generate(player, 42, prices());

        assertEquals(first, second);
        assertTrue(CoreGoodCatalog.catalog().findGood(first.goodId()).isPresent());
        assertTrue(first.quantity() >= 16 && first.quantity() <= 64 && first.quantity() % 16 == 0);
        assertEquals("minecraft:" + first.goodId().substring("econgrowth:".length()),
                first.itemId());
        assertEquals(Money.of(first.quantity() * 125L * 135L / 100L), first.reward());
    }

    @Test
    void contractRejectsInvalidQuantitiesAndUnnamespacedGoods() {
        assertThrows(IllegalArgumentException.class,
                () -> new MarketContract(1, "wheat", "minecraft:wheat", 16, Money.of(100)));
        assertThrows(IllegalArgumentException.class,
                () -> new MarketContract(1, "econgrowth:wheat", "minecraft:wheat", 0, Money.of(100)));
    }

    @Test
    void generationRejectsMissingInputsAndNoPricedCatalog() {
        UUID player = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> MarketContract.generate(player, -1, prices()));
        assertThrows(IllegalArgumentException.class,
                () -> MarketContract.generate(player, 1, null));
        assertThrows(IllegalStateException.class,
                () -> MarketContract.generate(player, 1,
                        new MarketPriceBook(0, CoreGoodCatalog.catalog(), java.util.List.of()).snapshot()));
    }
}
