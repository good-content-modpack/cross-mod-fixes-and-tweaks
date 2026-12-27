package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.DaylightProtectionPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class DaylightProtectionGameTests {
    private static final String DAYLIGHT = "cross_mod_fixes_daylight";
    private static final String ORDINARY_FIRE = "cross_mod_fixes_ordinary_fire";
    private static final java.util.Map<ServerLevel, DaylightFixtureWeather> WEATHER = new java.util.WeakHashMap<>();

    private DaylightProtectionGameTests() {
    }

    @GameTest(
            templateNamespace = BetterContentFixes.MOD_ID,
            template = "daylight_platform",
            batch = DAYLIGHT,
            timeoutTicks = 400)
    public static void zombiesDoNotIgniteUnderOpenSky(final GameTestHelper helper) {
        final Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        validateMobStaysOutOfSunBurn(helper, zombie, "zombie");
    }

    @GameTest(
            templateNamespace = BetterContentFixes.MOD_ID,
            template = "daylight_platform",
            batch = DAYLIGHT,
            timeoutTicks = 400)
    public static void skeletonsDoNotIgniteUnderOpenSky(final GameTestHelper helper) {
        final Skeleton skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(2, 1, 2));
        validateMobStaysOutOfSunBurn(helper, skeleton, "skeleton");
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "daylight_platform")
    public static void phantomsRetainVanillaDaylightBurning(final GameTestHelper helper) {
        final Phantom phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, new BlockPos(2, 1, 2));
        helper.assertTrue(
                !DaylightProtectionPolicy.disablesSunBurnTick(phantom),
                "Phantoms must retain their vanilla daylight-burn check");
        helper.succeed();
    }

    @GameTest(
            templateNamespace = BetterContentFixes.MOD_ID,
            template = "daylight_platform",
            batch = ORDINARY_FIRE,
            timeoutTicks = 200)
    public static void ordinaryFireStillIgnitesProtectedMobs(final GameTestHelper helper) {
        final Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        helper.assertTrue(
                DaylightProtectionPolicy.disablesSunBurnTick(zombie),
                "The configured daylight policy must protect zombies");
        zombie.setSecondsOnFire(8);
        helper.runAfterDelay(20, () -> {
            if (!zombie.isOnFire()) {
                helper.fail("Expected ordinary non-solar fire to keep burning the protected zombie");
                return;
            }
            helper.succeed();
        });
    }

    private static void validateMobStaysOutOfSunBurn(final GameTestHelper helper, final Mob mob, final String label) {
        helper.assertTrue(
                DaylightProtectionPolicy.disablesSunBurnTick(mob),
                "The configured daylight policy must protect the " + label);
        mob.clearFire();
        helper.runAfterDelay(200, () -> {
            if (mob.isOnFire()) {
                helper.fail("Expected " + label + " to remain unlit under daylight protection");
                return;
            }
            helper.succeed();
        });
    }

    @BeforeBatch(batch = DAYLIGHT)
    public static void beforeDaylight(ServerLevel level) { beginClearWeather(level, 6000L); }

    @AfterBatch(batch = DAYLIGHT)
    public static void afterDaylight(ServerLevel level) { restoreWeather(level); }

    @BeforeBatch(batch = ORDINARY_FIRE)
    public static void beforeOrdinaryFire(ServerLevel level) { beginClearWeather(level, 18000L); }

    @AfterBatch(batch = ORDINARY_FIRE)
    public static void afterOrdinaryFire(ServerLevel level) { restoreWeather(level); }

    private static void beginClearWeather(ServerLevel level, long dayTime) {
        DisposableGameTestWorld.require(level);
        if (WEATHER.containsKey(level)) throw new IllegalStateException("Daylight fixture batches cannot overlap");
        WEATHER.put(level, new DaylightFixtureWeather((ServerLevelData) level.getLevelData(), dayTime));
    }

    private static void restoreWeather(ServerLevel level) {
        var scope = WEATHER.remove(level);
        if (scope == null) throw new IllegalStateException("No daylight fixture weather state to restore");
        scope.close();
    }
}
