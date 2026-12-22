package com.bettercontent.bettercompatfixes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaBoatRecipeResourcesTest {
    private static final Path RECIPES = Path.of("src/main/resources/data/minecraft/recipes");
    private static final List<String> WOODS = List.of(
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo");

    @Test
    void everyVanillaWoodFamilyHasOneTconstructReinforcedBoatAndChestRecipe() throws IOException {
        for (String wood : WOODS) {
            final String boat = wood.equals("bamboo") ? "bamboo_raft" : wood + "_boat";
            final String chestBoat = wood.equals("bamboo") ? "bamboo_chest_raft" : wood + "_chest_boat";
            assertBoatRecipe(wood, boat);
            assertChestBoatRecipe(boat, chestBoat);
            assertManufacturingRecipes(wood, boat, chestBoat);
        }
    }

    private static void assertBoatRecipe(final String wood, final String boat) throws IOException {
        final JsonObject recipe = activeRecipe(boat);
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        assertEquals("minecraft:" + boat, recipe.getAsJsonObject("result").get("item").getAsString());
        assertEquals("minecraft:" + wood + "_planks", recipe.getAsJsonObject("key").getAsJsonObject("P").get("item").getAsString());
        final JsonObject handle = recipe.getAsJsonObject("key").getAsJsonObject("H");
        assertEquals("tconstruct:material", handle.get("type").getAsString());
        assertEquals("tconstruct:tool_handle", handle.get("item").getAsString());
    }

    private static void assertChestBoatRecipe(final String boat, final String chestBoat) throws IOException {
        final JsonObject recipe = activeRecipe(chestBoat);
        assertEquals("minecraft:crafting_shapeless", recipe.get("type").getAsString());
        assertEquals("minecraft:" + chestBoat, recipe.getAsJsonObject("result").get("item").getAsString());
        final JsonArray ingredients = recipe.getAsJsonArray("ingredients");
        assertTrue(ingredients.asList().stream()
                .map(element -> element.getAsJsonObject())
                .anyMatch(element -> element.has("item") && element.get("item").getAsString().equals("minecraft:" + boat)));
        assertEquals(2L, ingredients.asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(element -> element.has("type") && element.get("type").getAsString().equals("tconstruct:material"))
                .filter(element -> element.get("item").getAsString().equals("tconstruct:tool_binding"))
                .count());
    }

    private static void assertManufacturingRecipes(String wood, String boat, String chestBoat) throws IOException {
        var hull = branch(boat, 0, "better_manufacturing");
        assertEquals("better_manufacturing:part_variant", hull.get("type").getAsString());
        assertEquals("better_manufacturing:minecraft/boat", hull.get("function").getAsString());
        assertEquals("minecraft:" + boat, hull.getAsJsonObject("result").get("item").getAsString());
        assertEquals("minecraft:" + wood + "_planks", hull.getAsJsonObject("key").getAsJsonObject("P").get("item").getAsString());
        assertEquals(JsonParser.parseString("{\"item\":\"tconstruct:tool_handle\"}"), hull.getAsJsonObject("key").get("H"));
        assertEquals(JsonParser.parseString("[\"H H\",\"PHP\",\"PPP\"]"), hull.get("pattern"));
        assertEquals(JsonParser.parseString("""
            [{"role":"port","slot":0},{"role":"starboard","slot":2},{"role":"brace","slot":4}]
            """), hull.get("parts"));
        var upgrade = branch(chestBoat, 0, "better_manufacturing");
        assertEquals("better_manufacturing:chest_boat", upgrade.get("type").getAsString());
        assertEquals("minecraft:" + chestBoat, upgrade.getAsJsonObject("result").get("item").getAsString());
        assertEquals(JsonParser.parseString("""
            [{"item":"minecraft:%s"},{"item":"minecraft:chest"},
             {"item":"tconstruct:tool_binding"},{"item":"tconstruct:tool_binding"}]
            """.formatted(boat)), upgrade.get("ingredients"));
    }

    private static JsonObject activeRecipe(final String id) throws IOException {
        return branch(id, 1, "tconstruct"); // Original TCon-only fallback.
    }

    private static JsonObject branch(String id, int index, String mod) throws IOException {
        final JsonObject root = JsonParser.parseString(Files.readString(RECIPES.resolve(id + ".json"))).getAsJsonObject();
        assertEquals("forge:conditional", root.get("type").getAsString());
        assertEquals(2, root.getAsJsonArray("recipes").size());
        final JsonObject entry = root.getAsJsonArray("recipes").get(index).getAsJsonObject();
        assertEquals(1, entry.getAsJsonArray("conditions").size());
        assertEquals("forge:mod_loaded", entry.getAsJsonArray("conditions").get(0).getAsJsonObject().get("type").getAsString());
        assertEquals(mod, entry.getAsJsonArray("conditions").get(0).getAsJsonObject().get("modid").getAsString());
        return entry.getAsJsonObject("recipe");
    }
}
