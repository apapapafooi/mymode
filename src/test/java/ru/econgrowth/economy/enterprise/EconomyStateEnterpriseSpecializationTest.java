package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateEnterpriseSpecializationTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void specializationIsOwnerScopedUnlockedByLevelTwoAndPaidOnChanges() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 2, 12_000, 12_000, 0));

        assertEquals(EnterpriseSpecialization.STANDARD,
                economy.enterpriseSpecialization(owner, enterpriseId));
        assertEquals(EconomyState.EnterpriseSpecializationResult.ENTERPRISE_NOT_FOUND,
                economy.setEnterpriseSpecialization(stranger, enterpriseId, EnterpriseSpecialization.EXPANSION));

        assertEquals(EconomyState.EnterpriseSpecializationResult.CHANGED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.EXPANSION));
        assertEquals(Money.of(6_300), economy.balanceOfPlayer(owner));
        assertEquals(EnterpriseSpecialization.EXPANSION,
                economy.enterpriseSpecialization(owner, enterpriseId));

        assertEquals(EconomyState.EnterpriseSpecializationResult.CHANGED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.ECONOMY));
        assertEquals(Money.of(4_500), economy.balanceOfPlayer(owner));

        assertEquals(EconomyState.EnterpriseSpecializationResult.CHANGED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.STANDARD));
        assertEquals(Money.of(2_700), economy.balanceOfPlayer(owner));
        assertEquals(EconomyState.EnterpriseSpecializationResult.UNCHANGED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.STANDARD));
        assertEquals(Money.of(2_700), economy.balanceOfPlayer(owner));
    }

    @Test
    void expansionProfileChangesRealRecipeOutputAndChargedCycleCost() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        EnterpriseState enterprise = new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 2, 12_000, 10_000, 0);
        economy.addEnterprise(enterprise);
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 8));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        assertTrue(warehouse.insert(new ItemStack(Items.WHEAT, 10)).isEmpty());
        assertEquals(EnterpriseState.ResumeResult.RESUMED,
                enterprise.resume(0, true, true, true));
        economy.markEnterpriseChanges();

        assertEquals(EconomyState.EnterpriseSpecializationResult.CHANGED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.EXPANSION));
        var recipe = new EnterpriseRecipe("econgrowth:test_expansion_recipe",
                java.util.List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 1)),
                java.util.List.of(new ItemStack(Items.BREAD, 4)));

        var result = economy.completeDueEnterpriseCycle(
                owner, enterpriseId, recipe, Money.of(1_000), 12_000);

        assertTrue(result.accepted());
        assertEquals(9, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(5, warehouse.count(new ItemStack(Items.BREAD)));
        assertEquals(Money.of(5_000), economy.balanceOfPlayer(owner));
        assertEquals(1, economy.enterpriseBusinessStats(owner, enterpriseId).completedCycles());
        assertEquals(1_300, economy.enterpriseBusinessStats(owner, enterpriseId).productionCostUnits());
    }

    @Test
    void levelOneAndInsufficientBalanceCannotChangeSpecialization() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));

        assertEquals(EconomyState.EnterpriseSpecializationResult.MODERNIZATION_REQUIRED,
                economy.setEnterpriseSpecialization(owner, enterpriseId, EnterpriseSpecialization.EXPANSION));
        assertTrue(economy.chargePlayer(owner, Money.of(7_000)));
        UUID modernizedEnterpriseId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                modernizedEnterpriseId, owner, "econgrowth:sawmill", 2, 12_000, 12_000, 0));
        assertEquals(EconomyState.EnterpriseSpecializationResult.INSUFFICIENT_FUNDS,
                economy.setEnterpriseSpecialization(
                        owner, modernizedEnterpriseId, EnterpriseSpecialization.EXPANSION));
        assertEquals(EnterpriseSpecialization.STANDARD,
                economy.enterpriseSpecialization(owner, modernizedEnterpriseId));
    }
}
