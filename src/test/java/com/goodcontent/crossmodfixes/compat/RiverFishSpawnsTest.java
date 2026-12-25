package com.goodcontent.crossmodfixes.compat;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiverFishSpawnsTest {
    @Test void requiresTwoWaterBlocksIncludingAnActualDynamicRiver() {
        var river = new ResourceLocation("dynamicwaters:river_water");
        var water = new ResourceLocation("minecraft:water");
        assertTrue(RiverFishSpawns.riverColumn(river, river));
        assertTrue(RiverFishSpawns.riverColumn(water, river));
        assertTrue(RiverFishSpawns.riverColumn(river, water));
        assertFalse(RiverFishSpawns.riverColumn(water, water));
        assertFalse(RiverFishSpawns.riverColumn(river, new ResourceLocation("minecraft:air")));
        assertFalse(RiverFishSpawns.riverColumn(new ResourceLocation("minecraft:stone"), river));
    }

    @Test void onlyApprovedRiverFishGetSmallSchools() {
        assertEquals(3, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:catfish")));
        assertEquals(2, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:megapiranha")));
        assertEquals(1, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:alligator_gar")));
        for (String excluded : new String[]{"thalassophobia:leech", "thalassophobia:bull_shark",
                "thalassophobia:big_catfish", "untamedwilds:catfish", "minecraft:salmon"}) {
            assertEquals(0, RiverFishSpawns.limit(new ResourceLocation(excluded)));
        }
    }
}
