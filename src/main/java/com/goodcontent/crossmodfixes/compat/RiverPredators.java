package com.goodcontent.crossmodfixes.compat;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.registries.ForgeRegistries;

/** Replenish megapiranha schools only. No saved counters or forced chunks. */
final class RiverPredators {
    static final ResourceLocation PIRANHA = new ResourceLocation("thalassophobia", "megapiranha");
    static final LightLayer SPAWN_LIGHT = LightLayer.BLOCK;
    static final int RANGE = 25;
    private static final int PLAYER_CLEARANCE = 24;

    static boolean inRefillBand(double distanceSquared) {
        return distanceSquared > PLAYER_CLEARANCE * PLAYER_CLEARANCE && distanceSquared <= RANGE * RANGE;
    }
    private static final UUID FOLLOW_BONUS = UUID.fromString("5307c572-a6f8-4d15-a2ea-e6453cb6cbbc");

    // Keep the native base in saves and leave other modifiers intact.
    static void adjustFollowRange(AttributeInstance follow) {
        if (follow == null || follow.getModifier(FOLLOW_BONUS) != null) return;
        follow.addTransientModifier(new AttributeModifier(FOLLOW_BONUS, "Megapiranha follow range",
                RANGE - follow.getBaseValue(), AttributeModifier.Operation.ADDITION));
    }

    private RiverPredators() {}

    static int maximum(ResourceLocation id) {
        return PIRANHA.equals(id) ? RiverFishSpawns.limit(id) : 0;
    }

    static int missing(ResourceLocation id, int present) {
        return Math.max(0, maximum(id) - present);
    }

    static boolean refillDue(long tick, int playerId) {
        return (tick + playerId) % 10 == 0;
    }

    static boolean unlit(int blockLight) {
        return blockLight == 0;
    }

    private static boolean river(ServerLevel level, BlockPos pos, BlockState state) {
        return RiverFishSpawns.RIVER.equals(ForgeRegistries.BLOCKS.getKey(state.getBlock()))
                || (state.is(Blocks.WATER) && level.getBiome(pos).is(Biomes.RIVER));
    }

    private static boolean habitat(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var lower = level.getBlockState(pos);
        boolean lowerRiver = river(level, pos, lower);
        if (!lowerRiver && !lower.is(Blocks.WATER)) return false;
        var upperPos = pos.above();
        var upper = level.getBlockState(upperPos);
        return (lowerRiver && upper.is(Blocks.WATER)) || river(level, upperPos, upper);
    }

    private static boolean nativeRiverColumn(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var lower = level.getBlockState(pos);
        if (river(level, pos, lower)) return true; // Native attempts may be at the exposed surface.
        var above = pos.above();
        return lower.is(Blocks.WATER) && !level.isOutsideBuildHeight(above)
                && river(level, above, level.getBlockState(above));
    }

    private static int count(ServerLevel level, EntityType<?> type, BlockPos pos) {
        return level.getEntities((Entity) null, new AABB(pos).inflate(RANGE),
                e -> e.getType() == type && e.isAlive()).size();
    }

    // Also constrain native rolls, including those made while two players share a river.
    static void cap(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD) return;
        var type = event.getEntity().getType();
        var id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        int max = maximum(id);
        var pos = event.getEntity().blockPosition();
        if (max > 0 && nativeRiverColumn(level, pos) && (!unlit(level.getBrightness(SPAWN_LIGHT, pos))
                || count(level, type, pos) >= max))
            event.setResult(Event.Result.DENY);
    }

    static void replenish(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            // Stagger bounded half-second passes across players.
            if (refillDue(level.getGameTime(), player.getId())) attempt(level, player);
        }
    }

    private static void attempt(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        var type = ForgeRegistries.ENTITY_TYPES.getValue(PIRANHA);
        if (type == null) return;
        var random = level.random;
        for (int i = 0; i < 32; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = (PLAYER_CLEARANCE + RANGE) / 2.0;
            var sample = BlockPos.containing(player.getX() + radius * Math.cos(angle), player.getY(),
                    player.getZ() + radius * Math.sin(angle));
            if (!level.hasChunkAt(sample) || !level.isPositionEntityTicking(sample)) continue;
            var surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample).below();
            if (Math.abs(surface.getY() - player.getY()) > 16 || !river(level, surface, level.getBlockState(surface))) continue;
            var center = surface.below();
            if (!unlit(level.getBrightness(SPAWN_LIGHT, center)) || !habitat(level, center)) continue;
            int size = missing(PIRANHA, count(level, type, center));
            if (size == 0) return;
            SpawnGroupData data = null;
            for (int n = 0; n < 96 && size > 0; n++) {
                var column = center.offset(random.nextInt(13) - 6, 0, random.nextInt(13) - 6);
                if (!level.hasChunkAt(column) || !level.isPositionEntityTicking(column)) continue;
                var top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                var pos = top.below(2);
                if (!inRefillBand(player.distanceToSqr(pos.getX() + .5, pos.getY(), pos.getZ() + .5))
                        || Math.abs(pos.getY() - center.getY()) > 5 || !level.getWorldBorder().isWithinBounds(pos)
                        || !unlit(level.getBrightness(SPAWN_LIGHT, pos)) || !habitat(level, pos)
                        || level.hasNearbyAlivePlayer(pos.getX() + .5, pos.getY(), pos.getZ() + .5, PLAYER_CLEARANCE)
                        || level.getSharedSpawnPos().closerThan(pos, 24)) continue;
                if (!level.getEntities((Entity) null, new AABB(pos), e -> e.getType() == type).isEmpty()) continue;
                if (!SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, random)) continue;
                if (!(type.create(level) instanceof Mob mob)) return;
                mob.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, random.nextFloat() * 360, 0);
                if (!level.noCollision(mob) || !ForgeEventFactory.checkSpawnPosition(mob, level, MobSpawnType.NATURAL)) continue;
                data = ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(pos),
                        MobSpawnType.NATURAL, data, null);
                if (!mob.isSpawnCancelled() && level.addFreshEntity(mob)) size--;
            }
            return;
        }
    }
}
