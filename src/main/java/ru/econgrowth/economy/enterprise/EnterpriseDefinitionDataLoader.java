package ru.econgrowth.economy.enterprise;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.econgrowth.economy.money.Money;

import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Loads virtual enterprise definitions from data/<namespace>/enterprises/*.json. */
public final class EnterpriseDefinitionDataLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("EconGrowth/EnterpriseDefinitions");

    private EnterpriseDefinitionDataLoader() {}

    public static void register() {
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public Identifier getFabricId() {
                        return Identifier.of("econgrowth", "enterprise_definitions");
                    }

                    @Override
                    public void reload(ResourceManager manager) {
                        load(manager);
                    }
                });
    }

    public static int load(MinecraftServer server) {
        return load(server.getResourceManager());
    }

    public static int load(ResourceManager manager) {
        Map<Identifier, Resource> resources = manager.findResources(
                "enterprises", id -> id.getPath().endsWith(".json"));
        List<EnterpriseDefinition> parsed = new ArrayList<>();
        int loaded = 0;
        int invalid = 0;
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
                parsed.add(definition);
                loaded++;
            } catch (Exception exception) {
                invalid++;
                LOGGER.error("Invalid enterprise definition {}; rejecting complete datapack snapshot",
                        entry.getKey(), exception);
            }
        }
        if (invalid > 0) {
            LOGGER.error("Enterprise definition reload rejected: {} invalid resource(s); retaining previous catalog",
                    invalid);
            return 0;
        }
        try {
            EnterpriseDefinitionCatalog.global().replaceAll(parsed);
        } catch (IllegalArgumentException exception) {
            LOGGER.error("Enterprise definition reload rejected; retaining previous catalog", exception);
            return 0;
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
