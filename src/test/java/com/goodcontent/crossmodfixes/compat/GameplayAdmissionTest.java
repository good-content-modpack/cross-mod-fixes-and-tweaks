package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.compat.ae2.SourcePayment;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameplayAdmissionTest {
    @BeforeAll static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap();
        } catch (ExceptionInInitializerError failure) {
            // These registry-only assertions run without Forge's transformed network events.
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof NoSuchMethodException && cause.getMessage() != null
                        && cause.getMessage().startsWith("net.minecraftforge.network.NetworkEvent")) return;
            }
            throw failure;
        }
    }

    @Test void cappingSchoolPreservesNativeMinimumAndWeightWheneverPossible() {
        var outside = new SpawnerData(EntityType.COD, 9, 4, 6);
        var capped = RiverFishSpawns.cappedSchool(outside, 3);
        assertEquals(3, capped.minCount);
        assertEquals(3, capped.maxCount);
        assertEquals(outside.getWeight(), capped.getWeight());
        assertEquals(2, RiverFishSpawns.cappedSchool(new SpawnerData(EntityType.COD, 1, 2, 6), 3).minCount);
        assertSame(capped, RiverFishSpawns.cappedSchool(capped, 3));
    }

    @Test void firstSampleAndVerticalMovementDoNotConsultChanceOrRng() {
        var start = new DecorativeVegetationTrample.Sample(Level.OVERWORLD, BlockPos.ZERO, new Vec3(.9, 0, .5));
        var vertical = new DecorativeVegetationTrample.Sample(Level.OVERWORLD, BlockPos.ZERO.above(), new Vec3(.9, 1.1, .5));
        assertFalse(DecorativeVegetationTrample.admit(null, start, () -> fail("config"), () -> fail("block"), () -> fail("RNG")));
        assertFalse(DecorativeVegetationTrample.admit(start, vertical, () -> fail("config"), () -> fail("block"), () -> fail("RNG")));
    }

    @Test void horizontalPositionCrossingUsesOnlyAnEligibleDecorativeRoll() {
        var start = new DecorativeVegetationTrample.Sample(Level.OVERWORLD, BlockPos.ZERO, new Vec3(.9, 0, .5));
        var end = new DecorativeVegetationTrample.Sample(Level.OVERWORLD, BlockPos.ZERO.east(), new Vec3(1.1, 0, .5));
        assertFalse(DecorativeVegetationTrample.admit(start, end, () -> 0, () -> fail("block"), () -> fail("RNG")));
        assertFalse(DecorativeVegetationTrample.admit(start, end, () -> 1, () -> false, () -> fail("RNG")));
        assertTrue(DecorativeVegetationTrample.admit(start, end, () -> 1, () -> true, () -> .999));
    }

    @Test void aPickupCallbackMayDiscardALaterSnapshotEntry() {
        var retained = new java.util.HashSet<>(List.of(1, 2));
        var touched = new java.util.ArrayList<Integer>();
        ExtendedItemPickup.touchRetained(List.of(1, 2), retained::contains, item -> {
            touched.add(item);
            retained.remove(2);
        });
        assertEquals(List.of(1), touched);
    }

    @Test void invalidEarlierCookeryRecipeDoesNotHideUsableRecipe() {
        var a = new ResourceLocation("test:a");
        var b = new ResourceLocation("test:b");
        var c = new ResourceLocation("test:c");
        assertEquals("fd", OffhandCutting.firstValid(Stream.of(c, a), id -> id, b, "fd", id -> {
            assertEquals(a, id);
            return null;
        }));
        assertEquals("kc", OffhandCutting.firstValid(Stream.of(b, a), id -> id, c, "fd", id -> id.equals(b) ? "kc" : null));
    }

    @Test void fixedOutputsNeedAUsableEntryAndNoNulls() {
        assertFalse(OffhandCutting.validFixedResults(List.of(0, 0), count -> count > 0));
        assertFalse(OffhandCutting.validFixedResults(Arrays.asList(1, null), count -> count > 0));
        assertTrue(OffhandCutting.validFixedResults(List.of(0, 2), count -> count > 0));
    }

    @Test void ceilingSupportRequiresInBoundsSpawnSpace() {
        var level = LevelHeightAccessor.create(-64, 384);
        assertFalse(BoundedIncubatorSpawnSearch.hasSpawnHeight(level, new BlockPos(0, 319, 0)));
        assertTrue(BoundedIncubatorSpawnSearch.hasSpawnHeight(level, new BlockPos(0, 318, 0)));
    }

    @Test void chestPreflightCapsBudgetAndStopsWhenLocalBufferIsEmpty() {
        assertEquals(0, SourcePayment.capLocalDraw(10, requested -> 0));
        assertEquals(4, SourcePayment.capLocalDraw(10, requested -> 4));
        assertEquals(10, SourcePayment.capLocalDraw(10, requested -> 15));
        assertEquals(0, SourcePayment.capLocalDraw(Double.NaN, requested -> fail("invalid request")));
    }
}
