package ru.econgrowth.economy.enterprise;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resource.Resource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.econgrowth.economy.money.Money;

import java.io.Reader;
import java.math.BigDecimal;
import java.util.Map;

/** Loads virtual enterprise definitions from data/<namespace>/enterprises/*.json. */
public final class EnterpriseDefinitionDataLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("EconGrowth/EnterpriseDefinitions");

    private EnterpriseDefinitionDataLoader() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(EnterpriseDefinitionDataLoader::load);
    }

    public static int load(MinecraftServer server) {
        EnterpriseDefinitionCatalog catalog = EnterpriseDefinitionCatalog.global();
        catalog.clear();
        Map<Identifier, Resource> resources = server.getResourceManager().findResources(
                "enterprises", id -> id.getPath().endsWith(".json"));
        int loaded = 0;
        for (Map.Entry<Identifier, Resource> entry : resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            try (Reader reader = entry.getValue().getReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                String id = string(json, "id");
                EnterpriseDefinition definition = new EnterpriseDefinition(
                        id,
                        Money.of(integer(json, "purchase_cost")),
                        integer(json, "initial_cycle_duration_ticks"),
                        Math.toIntExact(integer(json, "initial_output_multiplier_bps")),
                        Math.toIntExact(integer(json, "warehouse_slots")));
                catalog.register(definition);
                loaded++;
            } catch (Exception exception) {
                LOGGER.error("Skipping invalid enterprise definition {}", entry.getKey(), exception);
            }
        }
        LOGGER.info("Loaded {} EconGrowth enterprise definitions", loaded);
        return loaded;
    }

    private static String string(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()
                || !json.getAsJsonPrimitive(key).isString()) {
            throw new IllegalArgumentException("Missing string field: " + key);
        }
        String value = json.get(key).getAsString();
        if (value.isBlank()) throw new IllegalArgumentException("Blank field: " + key);
        return value;
    }

    private static long integer(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()
                || !json.getAsJsonPrimitive(key).isNumber()) {
            throw new IllegalArgumentException("Missing numeric field: " + key);
        }
        return new BigDecimal(json.get(key).getAsString()).longValueExact();
    }
}
