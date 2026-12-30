package ru.econgrowth.economy.enterprise;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.econgrowth.economy.money.Money;

import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Map;

/**
 * Loads optional enterprise production profiles from datapack resources:
 * data/<namespace>/enterprise_recipes/*.json.
 * No recipe, price or enterprise type is invented by the code.
 */
public final class EnterpriseRecipeDataLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("EconGrowth/EnterpriseData");

    private EnterpriseRecipeDataLoader() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(EnterpriseRecipeDataLoader::load);
    }

    public static int load(MinecraftServer server) {
        EnterpriseRecipeCatalog catalog = EnterpriseRecipeCatalog.global();
        catalog.clear();
        ResourceManager manager = server.getResourceManager();
        Map<Identifier, Resource> resources = manager.findResources(
                "enterprise_recipes", id -> id.getPath().endsWith(".json"));
        int loaded = 0;
        for (Map.Entry<Identifier, Resource> entry : resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            try (Reader reader = entry.getValue().getReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                String enterpriseId = requiredString(json, "enterprise");
                String recipeId;
                if (json.has("id")) {
                    recipeId = requiredString(json, "id");
                } else {
                    String resourcePath = entry.getKey().getPath()
                            .substring("enterprise_recipes/".length());
                    resourcePath = resourcePath.substring(0, resourcePath.length() - ".json".length());
                    recipeId = Identifier.of(entry.getKey().getNamespace(), resourcePath).toString();
                }
                long cycleCost = requiredLong(json, "cycle_cost");
                if (cycleCost < 0) throw new IllegalArgumentException("cycle_cost cannot be negative");

                ArrayList<EnterpriseRecipe.Ingredient> inputs = new ArrayList<>();
                for (JsonElement element : requiredArray(json, "inputs")) {
                    JsonObject ingredient = element.getAsJsonObject();
                    Item item = resolveItem(requiredString(ingredient, "item"));
                    int count = requiredPositiveInt(ingredient, "count");
                    inputs.add(new EnterpriseRecipe.Ingredient(new ItemStack(item), count));
                }

                ArrayList<ItemStack> outputs = new ArrayList<>();
                for (JsonElement element : requiredArray(json, "outputs")) {
                    JsonObject output = element.getAsJsonObject();
                    String itemId = requiredString(output, "item");
                    if (!EnterpriseResourcePolicy.isAllowedOutput(itemId)) {
                        throw new IllegalArgumentException(
                                "Enterprise recipes cannot produce progression-skipping item: " + itemId);
                    }
                    Item item = resolveItem(itemId);
                    int count = requiredPositiveInt(output, "count");
                    outputs.add(new ItemStack(item, count));
                }

                if (catalog.find(enterpriseId).isPresent()) {
                    throw new IllegalArgumentException("Duplicate profile for " + enterpriseId);
                }
                EnterpriseRecipe recipe = new EnterpriseRecipe(recipeId, inputs, outputs);
                catalog.register(enterpriseId, recipe, Money.of(cycleCost));
                loaded++;
            } catch (Exception exception) {
                LOGGER.error("Skipping invalid enterprise recipe resource {}", entry.getKey(), exception);
            }
        }
        LOGGER.info("Loaded {} EconGrowth enterprise production profiles", loaded);
        return loaded;
    }

    private static Item resolveItem(String value) {
        Identifier id = Identifier.tryParse(value);
        if (id == null) throw new IllegalArgumentException("Invalid item identifier: " + value);
        return Registries.ITEM.getOrEmpty(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown item identifier: " + value));
    }

    private static String requiredString(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()
                || !json.getAsJsonPrimitive(key).isString()) {
            throw new IllegalArgumentException("Missing string field: " + key);
        }
        String value = json.get(key).getAsString();
        if (value.isBlank()) throw new IllegalArgumentException("Blank field: " + key);
        return value;
    }

    private static long requiredLong(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()
                || !json.getAsJsonPrimitive(key).isNumber()) {
            throw new IllegalArgumentException("Missing numeric field: " + key);
        }
        return new BigDecimal(json.get(key).getAsString()).longValueExact();
    }

    private static int requiredPositiveInt(JsonObject json, String key) {
        long value = requiredLong(json, key);
        if (value <= 0 || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid positive integer field: " + key);
        }
        return (int) value;
    }

    private static JsonArray requiredArray(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonArray() || json.getAsJsonArray(key).isEmpty()) {
            throw new IllegalArgumentException("Missing or empty array field: " + key);
        }
        return json.getAsJsonArray(key);
    }
}
