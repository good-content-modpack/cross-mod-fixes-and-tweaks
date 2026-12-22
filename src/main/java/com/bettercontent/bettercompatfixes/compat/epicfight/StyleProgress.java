package com.bettercontent.bettercompatfixes.compat.epicfight;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Epic Fight reserves the last two slots for dash and aerial attacks. */
record StyleProgress(int slot, boolean landed) {
    static final int DASH = -1;
    static final int AIR = -2;

    static boolean record(CompoundTag hits, List<ResourceLocation> motions, ResourceLocation hit) {
        if (!motions.contains(hit) || hits.getBoolean(hit.toString())) return false;
        hits.putBoolean(hit.toString(), true);
        return true;
    }

    static List<StyleProgress> checklist(List<ResourceLocation> motions, CompoundTag hits) {
        var result = new ArrayList<StyleProgress>();
        for (int i = 0; i < motions.size(); i++) {
            var motion = motions.get(i);
            if (motions.indexOf(motion) != i) continue;
            int slot = i == motions.size() - 1 ? AIR : i == motions.size() - 2 ? DASH : i + 1;
            result.add(new StyleProgress(slot, hits.getBoolean(motion.toString())));
        }
        return List.copyOf(result);
    }
}
