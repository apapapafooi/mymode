package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.persistence.EconomyState;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateInterEnterpriseTransferTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    private static Fixture fixture(int destinationSlots) {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        UUID otherOwner = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                sourceId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                destinationId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                UUID.randomUUID(), otherOwner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, sourceId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, destinationId, destinationSlots));
        return new Fixture(economy, owner, otherOwner, sourceId, destinationId,
                economy.enterpriseWarehouse(owner, sourceId).orElseThrow(),
                economy.enterpriseWarehouse(owner, destinationId).orElseThrow());
    }

    @Test
    void transfersRealGoodsBetweenOwnedWarehousesWithoutChangingMoney() {
        Fixture f = fixture(4);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        f.source.insert(new ItemStack(Items.WHEAT, 20));
        var balance = f.economy.balanceOfPlayer(f.owner);

        var result = f.economy.transferBetweenEnterpriseWarehouses(
                f.owner, f.sourceId, f.destinationId, wheat, 12);

        assertTrue(result.transferred());
        assertEquals(12, result.quantity());
        assertEquals(8, f.source.count(wheat));
        assertEquals(12, f.destination.count(wheat));
        assertEquals(balance, f.economy.balanceOfPlayer(f.owner));
    }

    @Test
    void rejectsTransferToAnotherPlayersWarehouseWithoutMutation() {
        Fixture f = fixture(4);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        f.source.insert(new ItemStack(Items.WHEAT, 20));
        UUID foreignEnterprise = f.economy.enterprise(f.owner, f.destinationId).orElseThrow().id();
        UUID unknownOwnedId = UUID.randomUUID();

        var result = f.economy.transferBetweenEnterpriseWarehouses(
                f.otherOwner, f.sourceId, foreignEnterprise, wheat, 5);

        assertEquals(EconomyState.EnterpriseWarehouseTransferStatus.ENTERPRISE_NOT_FOUND,
                result.status());
        assertEquals(20, f.source.count(wheat));
        assertEquals(0, f.destination.count(wheat));
        assertEquals(unknownOwnedId.toString().length(), 36);
    }

    @Test
    void fullDestinationLeavesSourceUntouched() {
        Fixture f = fixture(1);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        f.source.insert(new ItemStack(Items.WHEAT, 20));
        f.destination.insert(new ItemStack(Items.BREAD, 64));

        var result = f.economy.transferBetweenEnterpriseWarehouses(
                f.owner, f.sourceId, f.destinationId, wheat, 5);

        assertEquals(EconomyState.EnterpriseWarehouseTransferStatus.DESTINATION_FULL,
                result.status());
        assertEquals(20, f.source.count(wheat));
        assertEquals(0, f.destination.count(wheat));
        assertEquals(64, f.destination.count(new ItemStack(Items.BREAD)));
    }

    @Test
    void rejectsSameWarehouseAndInsufficientSource() {
        Fixture f = fixture(4);
        ItemStack wheat = new ItemStack(Items.WHEAT);

        assertEquals(EconomyState.EnterpriseWarehouseTransferStatus.INVALID_REQUEST,
                f.economy.transferBetweenEnterpriseWarehouses(
                        f.owner, f.sourceId, f.sourceId, wheat, 1).status());
        assertEquals(EconomyState.EnterpriseWarehouseTransferStatus.INSUFFICIENT_STOCK,
                f.economy.transferBetweenEnterpriseWarehouses(
                        f.owner, f.sourceId, f.destinationId, wheat, 1).status());
    }

    private record Fixture(EconomyState economy, UUID owner, UUID otherOwner,
                           UUID sourceId, UUID destinationId,
                           EnterpriseWarehouse source, EnterpriseWarehouse destination) {}
}
