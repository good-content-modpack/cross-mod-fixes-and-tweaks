package com.goodcontent.crossmodfixes.compat.epicfight;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Data owned by the pack. An absent table leaves every attack native. */
public final class GroundedBalance {
    private static final ResourceLocation TABLE = ResourceLocation.parse("cross_mod_fixes:combat/grounded.json");
    private static volatile Map<ResourceLocation, Float> deltas = Map.of();
    private GroundedBalance() {}

    static void reload(ResourceManager resources) {
        var file = resources.getResource(TABLE);
        if (file.isEmpty()) { deltas = Map.of(); return; }
        var next = new HashMap<ResourceLocation, Float>();
        try (var reader = file.get().openAsReader()) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                float delta = entry.getValue().getAsJsonObject().get("toolDelta").getAsFloat();
                if (!Float.isFinite(delta) || delta <= -1 || delta > 1)
                    throw new IllegalArgumentException("Invalid melee delta: " + entry.getKey());
                next.put(ResourceLocation.parse(entry.getKey()), delta);
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        if (next.size() != 39) throw new IllegalArgumentException("Incomplete grounded melee table");
        deltas = Map.copyOf(next);
    }

    public static float delta(ResourceLocation id) { return deltas.getOrDefault(id, 0f); }
}
