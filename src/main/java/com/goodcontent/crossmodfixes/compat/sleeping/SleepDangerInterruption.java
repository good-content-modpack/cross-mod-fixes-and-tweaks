package com.goodcontent.crossmodfixes.compat.sleeping;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import github.cosmicdan.sleepingoverhaul.SleepingOverhaul;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.fml.ModList;

/** Stops only Sleeping Overhaul's current timelapse when a sleeping player needs to respond. */
public final class SleepDangerInterruption {
    private static final double IMMEDIATE_THREAT_RANGE_SQUARED = 16.0D * 16.0D;

    private SleepDangerInterruption() {
    }

    public enum Reason {
        DAMAGE, HOSTILE_TARGET, DIRECTOR_WARNING, INJURY, FONT_WINDOW
    }

    // Other mods call interrupt directly even when our Forge listeners aren't registered.
    private static boolean timelapseActive() {
        return ModList.get().isLoaded("sleepingoverhaul") && SleepingOverhaul.serverState != null
                && SleepingOverhaul.serverState.isTimelapseActive();
    }

    /** Typed entry point for an owner that has admitted an immediate, player-actionable danger. */
    public static boolean interrupt(final ServerPlayer player, final Reason reason) {
        return player != null && reason != null && player.isSleeping() && stopIfActive(player);
    }

    /** Called from Sleeping Overhaul's recursive server-tick path before another simulated tick. */
    public static boolean interruptIfImmediateDanger(final MinecraftServer server) {
        if (server == null || !timelapseActive()) return false;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSleeping() && hasImmediateHostile(player)) return interrupt(player, Reason.HOSTILE_TARGET);
        }
        return false;
    }

    /** Called around real LivingEntity.hurt, before vanilla can clear the bed state. */
    public static boolean recordSleepingDamage(ServerPlayer player, BooleanSupplier original) {
        if (!player.isSleeping() || !BcFixesConfig.sleepingOverhaulInterruptImmediateDanger() || !timelapseActive()) {
            return original.getAsBoolean();
        }
        float health = player.getHealth(), absorption = player.getAbsorptionAmount();
        boolean accepted = original.getAsBoolean();
        if (damageLanded(accepted, health, player.getHealth(), absorption, player.getAbsorptionAmount())) stopIfActive(player);
        return accepted;
    }

    private static boolean stopIfActive(ServerPlayer player) {
        if (!BcFixesConfig.sleepingOverhaulInterruptImmediateDanger() || !timelapseActive()) return false;
        if (player.server instanceof SleepThreadEpisodes.Owner owner) owner.cross_mod_fixes$sleepEpisodes().interrupted();
        SleepingOverhaul.serverState.stopTimelapseNow(player.serverLevel());
        return true;
    }

    static boolean damageLanded(boolean accepted, float healthBefore, float healthAfter, float absorptionBefore, float absorptionAfter) {
        return accepted && (healthAfter < healthBefore || absorptionAfter < absorptionBefore);
    }

    /** Observe Forge's actual committed target, not the cancellable event proposal. */
    public static void onTargetCommitted(Mob mob, LivingEntity previous) {
        if (!(mob.getTarget() instanceof ServerPlayer player) || previous == player || !player.isSleeping()
                || !hasImmediateHostile(mob, player)) return;
        interrupt(player, Reason.HOSTILE_TARGET);
    }

    static boolean shouldInterrupt(final boolean timelapseActive, final boolean immediateDanger) {
        return timelapseActive && immediateDanger;
    }

    private static boolean hasImmediateHostile(final ServerPlayer player) {
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16.0D),
                mob -> hasImmediateHostile(mob, player)).stream().findFirst().isPresent();
    }

    private static boolean hasImmediateHostile(final Mob mob, final ServerPlayer player) {
        return mob instanceof Enemy && mob.isAlive() && mob.getTarget() == player
                && mob.distanceToSqr(player) <= IMMEDIATE_THREAT_RANGE_SQUARED && mob.hasLineOfSight(player);
    }
}
