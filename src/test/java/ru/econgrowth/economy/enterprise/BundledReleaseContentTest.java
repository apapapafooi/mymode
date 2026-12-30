package ru.econgrowth.economy.enterprise;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.GoodDefinition;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Validates the shipped datapack catalogue without requiring a launched Minecraft registry. */
class BundledReleaseContentTest {
    private static final List<String> ENTERPRISES = List.of(
            "farm", "sawmill", "bakery", "brickworks", "glassworks",
            "charcoal_kiln", "paper_mill", "stoneworks", "sugar_refinery",
            "confectionery", "smokehouse", "fish_smokehouse", "textile_mill",
            "pottery", "bookbindery", "mushroom_kitchen", "gold_smelter");

    @Test
    void allSeventeenEnterprisesHaveSafeMarketableProductionProfiles() throws IOException {
        assertEquals(17, ENTERPRISES.size());
        for (String id : ENTERPRISES) {
            String enterpriseId = "econgrowth:" + id;
            JsonObject definition = readJson("data/econgrowth/enterprises/" + id + ".json");
            JsonObject recipe = readJson("data/econgrowth/enterprise_recipes/" + id + ".json");

            assertEquals(enterpriseId, definition.get("id").getAsString(), id);
            assertTrue(definition.get("purchase_cost").getAsLong() > 0, id);
            assertTrue(definition.get("initial_cycle_duration_ticks").getAsLong() > 0, id);
            assertTrue(definition.get("warehouse_slots").getAsInt() > 0, id);

            assertEquals(enterpriseId, recipe.get("enterprise").getAsString(), id);
            assertTrue(recipe.get("cycle_cost").getAsLong() >= 0, id);
            validateItems(recipe.getAsJsonArray("inputs"), false, id);
            validateItems(recipe.getAsJsonArray("outputs"), true, id);
        }
    }

    @Test
    void allFortyTwoGoodsHaveRussianAndEnglishNames() throws IOException {
        JsonObject russian = readJson("assets/econgrowth/lang/ru_ru.json");
        JsonObject english = readJson("assets/econgrowth/lang/en_us.json");
        assertEquals(42, CoreGoodCatalog.catalog().size());
        for (GoodDefinition good : CoreGoodCatalog.catalog().all()) {
            assertTrue(russian.has(good.translationKey()), "Missing Russian name: " + good.id());
            assertTrue(english.has(good.translationKey()), "Missing English name: " + good.id());
        }
    }

    private static void validateItems(JsonArray entries, boolean outputs, String enterpriseId) {
        assertNotNull(entries, enterpriseId);
        assertFalse(entries.isEmpty(), enterpriseId);
        for (var element : entries) {
            JsonObject entry = element.getAsJsonObject();
            String itemId = entry.get("item").getAsString();
            int count = entry.get("count").getAsInt();
            assertTrue(itemId.contains(":"), enterpriseId + " item " + itemId);
            assertTrue(count > 0, enterpriseId + " count for " + itemId);
            if (outputs) {
                assertTrue(EnterpriseResourcePolicy.isAllowedOutput(itemId),
                        "Unsafe enterprise output: " + enterpriseId + " -> " + itemId);
                assertTrue(CoreGoodCatalog.catalog().findByItem(itemId).isPresent(),
                        "Enterprise output is not tradable: " + enterpriseId + " -> " + itemId);
            }
        }
    }

    private static JsonObject readJson(String path) throws IOException {
        InputStream stream = BundledReleaseContentTest.class.getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, "Missing bundled resource: " + path);
        try (InputStream input = stream;
             InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
