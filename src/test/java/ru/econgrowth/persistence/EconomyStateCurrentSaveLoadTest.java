package ru.econgrowth.persistence;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.money.Money;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class EconomyStateCurrentSaveLoadTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    @Test
    void currentSaveRestoresBalancesGrantLedgerTurnoverAndMarketSignals() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID playerId = UUID.fromString("00000000-0000-0000-0000-000000000201");
        original.ensurePlayerAccount(playerId);
        original.chargePlayer(playerId, Money.of(1_250));
        original.recordSuccessfulTurnover(
                RollingTurnover.Category.MANUAL_MARKET_SALE, 4, Money.of(900));
        original.recordMarketDemand("econgrowth:wheat", 7);
        original.recordMarketSupply("econgrowth:wheat", 3);
        original.setMarketPeriodIndex(12);

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(Money.of(EconomyState.STARTER_GRANT_UNITS - 1_250),
                restored.balanceOfPlayer(playerId));
        assertFalse(restored.ensurePlayerAccount(playerId),
                "A current-version save must preserve the starter-grant ledger");
        assertEquals(4, restored.turnoverDay());
        assertEquals(Money.of(900),
                restored.turnoverOf(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(12, restored.marketPeriodIndex());
        assertEquals(7, restored.marketSignalsSnapshot().get("econgrowth:wheat").demand());
        assertEquals(3, restored.marketSignalsSnapshot().get("econgrowth:wheat").supply());
    }
}
