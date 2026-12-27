package com.goodcontent.crossmodfixes.tconstruct;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Replaces the physical blank pattern only at known recipe ingredient positions. */
public final class PatternRecipeSubstitution {
    private static final String PATTERN = "tconstruct:pattern";
    private static final String CANVAS = "farmersdelight:canvas";

    private PatternRecipeSubstitution() {
    }

    public static Map<ResourceLocation, JsonElement> replace(final Map<ResourceLocation, JsonElement> recipes) {
        Map<ResourceLocation, JsonElement> updated = new LinkedHashMap<>();
        recipes.forEach((id, json) -> updated.put(id, replaceIngredient(json)));
        return updated;
    }

    static JsonElement replaceIngredient(final JsonElement element) {
        if (element == null) return null;
        JsonElement copy = element.deepCopy();
        if (copy.isJsonObject()) rewriteRecipe(copy.getAsJsonObject());
        return copy;
    }

    private static void rewriteRecipe(JsonObject recipe) {
        String type = string(recipe.get("type"));
        if (type.isEmpty()) return;
        if (type.indexOf(':') < 0) type = "minecraft:" + type;
        switch (type) {
            case "minecraft:crafting_shaped", "forge:crafting_shaped", "mantle:crafting_shaped_retextured" -> {
                JsonElement key = recipe.get("key");
                if (key instanceof JsonObject symbols) symbols.entrySet().forEach(symbol -> rewriteIngredient(symbol.getValue()));
            }
            case "minecraft:crafting_shapeless", "forge:crafting_shapeless" -> rewriteIngredient(recipe.get("ingredients"));
            case "minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking",
                    "minecraft:stonecutting" -> rewriteIngredient(recipe.get("ingredient"));
            case "minecraft:smithing_transform", "minecraft:smithing_trim" -> {
                rewriteIngredient(recipe.get("template"));
                rewriteIngredient(recipe.get("base"));
                rewriteIngredient(recipe.get("addition"));
            }
            case "tconstruct:casting_table", "tconstruct:casting_basin" -> rewriteIngredient(recipe.get("cast"));
            case "tconstruct:part_builder" -> rewriteIngredient(recipe.get("pattern_item"));
            case "forge:conditional" -> {
                if (recipe.get("recipes") instanceof JsonArray branches) for (JsonElement entry : branches) {
                    if (entry instanceof JsonObject branch && branch.get("recipe") instanceof JsonObject nested) rewriteRecipe(nested);
                }
            }
            default -> { } // Unknown serializer: leave its inputs and metadata alone.
        }
    }

    private static void rewriteIngredient(JsonElement element) {
        if (element instanceof JsonArray alternatives) {
            alternatives.forEach(PatternRecipeSubstitution::rewriteIngredient);
        } else if (element instanceof JsonObject ingredient) {
            switch (string(ingredient.get("type"))) {
                case "", "forge:nbt", "forge:partial_nbt" -> {
                    if (PATTERN.equals(string(ingredient.get("item")))) ingredient.addProperty("item", CANVAS);
                }
                case "forge:compound" -> rewriteIngredient(ingredient.get("children"));
                case "forge:difference" -> {
                    rewriteIngredient(ingredient.get("base"));
                    rewriteIngredient(ingredient.get("subtracted"));
                }
                case "forge:intersection" -> rewriteIngredient(ingredient.get("children"));
                default -> { }
            }
        }
    }

    private static String string(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }
}
