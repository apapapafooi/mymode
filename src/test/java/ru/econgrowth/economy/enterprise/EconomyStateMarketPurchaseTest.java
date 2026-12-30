package ru.econgrowth.economy.enterprise;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class EconomyStateMarketPurchaseTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void rollsBackMoneyAndMarketSupplyWhenInventoryConsumesOfferWithoutStoringIt() {
        EconomyState economy = new EconomyState();
        UUID playerId = UUID.randomUUID();
        economy.ensurePlayerAccount(playerId);
        economy.recordMarketSupply("econgrowth:wheat", 10);

        PlayerEntity player = mock(PlayerEntity.class);
        when(player.isInCreativeMode()).thenReturn(true);
        PlayerInventory inventory = spy(new PlayerInventory(player));
        doAnswer(invocation -> {
            ItemStack offered = invocation.getArgument(0);
            offered.decrement(offered.getCount());
            return true;
        }).when(inventory).insertStack(any(ItemStack.class));

        Money balanceBefore = economy.balanceOfPlayer(playerId);
        long supplyBefore = economy.marketSignalsSnapshot().get("econgrowth:wheat").supply();

        EconomyState.MarketPurchaseResult result = economy.purchasePlayerGoods(
                playerId, "econgrowth:wheat", 1, Money.of(1),
                new ItemStack(Items.WHEAT), inventory);

        assertEquals(EconomyState.MarketPurchaseStatus.INVENTORY_FULL, result.status());
        assertEquals(balanceBefore, economy.balanceOfPlayer(playerId));
        assertEquals(supplyBefore, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertTrue(inventory.main.stream().allMatch(ItemStack::isEmpty));
    }
}
