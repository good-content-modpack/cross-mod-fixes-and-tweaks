package com.goodcontent.crossmodfixes.compat;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiverFishSpawnsTest {
    @Test void blockLightButNotSkyLightProtectsUnderwaterSpawns() {
        assertSame(net.minecraft.world.level.LightLayer.BLOCK, RiverPredators.SPAWN_LIGHT);
        assertTrue(RiverPredators.unlit(0));
        for (int light = 1; light <= 15; light++) assertFalse(RiverPredators.unlit(light));
    }

    @Test void followRangeMatchesCapRadiusWithoutStackingOrChangingSavedBase() {
        var attr = new net.minecraft.world.entity.ai.attributes.RangedAttribute("test.follow", 25, 0, 2048);
        var follow = new net.minecraft.world.entity.ai.attributes.AttributeInstance(attr, ignored -> {});
        RiverPredators.adjustFollowRange(follow);
        RiverPredators.adjustFollowRange(follow);
        assertEquals(25, RiverPredators.RANGE);
        assertEquals(25.0, follow.getValue());
        assertEquals(25.0, follow.getBaseValue());
        follow = new net.minecraft.world.entity.ai.attributes.AttributeInstance(attr, ignored -> {});
        follow.setBaseValue(16);
        RiverPredators.adjustFollowRange(follow);
        RiverPredators.adjustFollowRange(follow);
        assertEquals(25.0, follow.getValue());
        assertEquals(16.0, follow.getBaseValue());
    }

    @Test void refillRespectsPlayerClearanceAndFollowRangeAfterSchoolScatter() {
        assertFalse(RiverPredators.inRefillBand(24 * 24));
        assertTrue(RiverPredators.inRefillBand(24.5 * 24.5));
        assertTrue(RiverPredators.inRefillBand(25 * 25));
        assertFalse(RiverPredators.inRefillBand(25 * 25 + 1));
    }

    @Test void refillChecksAreStaggeredEveryTenTicks() {
        for (int tick = 0; tick < 40; tick++) {
            assertEquals(tick % 10 == 0, RiverPredators.refillDue(tick, 10));
            assertEquals(tick % 10 == 9, RiverPredators.refillDue(tick, 11));
        }
    }

    @Test void onlyMegapiranhasRefillEveryVacancyUpToTwenty() {
        var fish = new ResourceLocation("thalassophobia:megapiranha");
        var croc = new ResourceLocation("thalassophobia:crocodile");
        assertEquals(20, RiverPredators.maximum(fish));
        assertEquals(0, RiverPredators.maximum(croc));
        for (int count = 0; count <= 41; count++) {
            assertEquals(0, RiverPredators.missing(croc, count));
            int size = RiverPredators.missing(fish, count);
            if (count >= 20) assertEquals(0, size);
            else assertEquals(20, count + size);
        }
        assertEquals(0, RiverPredators.missing(new ResourceLocation("thalassophobia:leech"), 0));
    }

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

    @Test void onlyApprovedRiverFishGetPlacementRepairAndMegapiranhasKeepNativeMaximum() {
        assertEquals(3, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:catfish")));
        assertEquals(20, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:megapiranha")));
        assertEquals(1, RiverFishSpawns.limit(new ResourceLocation("thalassophobia:alligator_gar")));
        for (String excluded : new String[]{"thalassophobia:leech", "thalassophobia:bull_shark",
                "thalassophobia:big_catfish", "untamedwilds:catfish", "minecraft:salmon"}) {
            assertEquals(0, RiverFishSpawns.limit(new ResourceLocation(excluded)));
        }
    }
}
