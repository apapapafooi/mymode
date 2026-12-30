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
    void purchasesMarketGoodsDirectlyIntoOwnedEnterpriseWarehouse() {
        EconomyState economy = new EconomyState();
        UUID ownerId = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(ownerId);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(ownerId, enterpriseId, 2));
        economy.recordMarketSupply("econgrowth:wheat", 10);

        Money balanceBefore = economy.balanceOfPlayer(ownerId);
        var result = economy.purchaseEnterpriseGoods(
                ownerId, enterpriseId, "econgrowth:wheat", 4,
                Money.of(2), new ItemStack(Items.WHEAT));

        assertTrue(result.purchased());
        assertEquals(Money.of(8), result.totalCost());
        assertEquals(balanceBefore.minus(Money.of(8)), economy.balanceOfPlayer(ownerId));
        assertEquals(4, economy.enterpriseWarehouse(ownerId, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertEquals(6, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertEquals(4, economy.marketSignalsSnapshot().get("econgrowth:wheat").demand());
    }

    @Test
    void rejectsEnterpriseProcurementWithoutChangingFundsOrMarketWhenStockIsInsufficient() {
        EconomyState economy = new EconomyState();
        UUID ownerId = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(ownerId);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(ownerId, enterpriseId, 2));
        economy.recordMarketSupply("econgrowth:wheat", 2);

        Money balanceBefore = economy.balanceOfPlayer(ownerId);
        var result = economy.purchaseEnterpriseGoods(
                ownerId, enterpriseId, "econgrowth:wheat", 3,
                Money.of(2), new ItemStack(Items.WHEAT));

        assertEquals(EconomyState.EnterpriseMarketPurchaseStatus.INSUFFICIENT_STOCK, result.status());
        assertEquals(balanceBefore, economy.balanceOfPlayer(ownerId));
        assertEquals(0, economy.enterpriseWarehouse(ownerId, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertEquals(2, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
    }

    @Test
    void rejectsEnterpriseProcurementForAnotherOwnersWarehouse() {
        EconomyState economy = new EconomyState();
        UUID ownerId = UUID.randomUUID();
        UUID otherOwnerId = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(ownerId);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, otherOwnerId, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(otherOwnerId, enterpriseId, 2));
        economy.recordMarketSupply("econgrowth:wheat", 10);

        var result = economy.purchaseEnterpriseGoods(
                ownerId, enterpriseId, "econgrowth:wheat", 1,
                Money.of(2), new ItemStack(Items.WHEAT));

        assertEquals(EconomyState.EnterpriseMarketPurchaseStatus.ENTERPRISE_NOT_FOUND, result.status());
        assertEquals(10, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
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
