package ru.econgrowth;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.econgrowth.persistence.EconomyState;
import ru.econgrowth.network.BankingNetworking;
import ru.econgrowth.network.MarketNetworking;
import ru.econgrowth.network.EnterpriseNetworking;
import ru.econgrowth.economy.enterprise.EnterpriseWorldTicker;
import ru.econgrowth.economy.market.BetaMarketService;
import ru.econgrowth.economy.enterprise.EnterpriseRecipeDataLoader;
import ru.econgrowth.economy.enterprise.EnterpriseDefinitionDataLoader;

/** Common entrypoint and server-side economy wiring. */
public final class EconGrowth implements ModInitializer {
    public static final String MOD_ID = "econgrowth";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        BankingNetworking.register();
        MarketNetworking.register();
        EnterpriseNetworking.register();
        EnterpriseWorldTicker.register();
        BetaMarketService.register();
        EnterpriseRecipeDataLoader.register();
        EnterpriseDefinitionDataLoader.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            EconomyState state = EconomyState.get(server);
            if (state.ensurePlayerAccount(handler.player)) {
                LOGGER.info("Issued one-time EconGrowth starter grant of {} units to {}",
                        EconomyState.STARTER_GRANT_UNITS, handler.player.getGameProfile().getName());
            }
        });
        LOGGER.info("EconGrowth initialized.");
    }
}
