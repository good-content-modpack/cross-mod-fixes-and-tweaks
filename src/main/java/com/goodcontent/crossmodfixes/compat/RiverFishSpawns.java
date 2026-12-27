package com.goodcontent.crossmodfixes.compat;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Repair literal-water placement and retain native megapiranha school rolls. */
public final class RiverFishSpawns {
    static final ResourceLocation RIVER = new ResourceLocation("dynamicwaters", "river_water");
    private static final ResourceLocation WATER = new ResourceLocation("minecraft", "water");
    private static final Map<ResourceLocation, Integer> LIMITS = Map.of(
            new ResourceLocation("thalassophobia", "catfish"), 3,
            RiverPredators.PIRANHA, 20,
            new ResourceLocation("thalassophobia", "alligator_gar"), 1);
    // NaturalSpawner checks membership again by identity for each candidate in a school.
    private static final Map<SpawnerData, SpawnerData> SCHOOLS = Collections.synchronizedMap(new WeakHashMap<>());

    private RiverFishSpawns() {}

    static int limit(ResourceLocation id) {
        return id == null ? 0 : LIMITS.getOrDefault(id, 0);
    }

    static boolean riverColumn(ResourceLocation lower, ResourceLocation upper) {
        return (RIVER.equals(lower) && (RIVER.equals(upper) || WATER.equals(upper)))
                || (WATER.equals(lower) && RIVER.equals(upper));
    }

    private static boolean riverColumn(LevelAccessor level, BlockPos pos) {
        if (level == null || !level.hasChunkAt(pos)) return false;
        var lower = ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock());
        return (RIVER.equals(lower) || WATER.equals(lower))
                && riverColumn(lower, ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos.above()).getBlock()));
    }

    @SubscribeEvent
    public static void followRange(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob
                && RiverPredators.PIRANHA.equals(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()))) {
            RiverPredators.adjustFollowRange(mob.getAttribute(Attributes.FOLLOW_RANGE));
        }
    }

    @SubscribeEvent
    public static void replenish(net.minecraftforge.event.TickEvent.LevelTickEvent event) {
        RiverPredators.replenish(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void cap(MobSpawnEvent.PositionCheck event) {
        RiverPredators.cap(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void schools(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.WATER_CREATURE) return;
        var entries = event.getSpawnerDataList();
        if (entries.isEmpty() || !riverColumn(event.getLevel(), event.getPos())) return;
        // Forge exposes a live view. Replacements are appended after the remaining originals.
        for (int index = 0, remaining = entries.size(); remaining > 0; remaining--) {
            var entry = entries.get(index);
            int cap = limit(ForgeRegistries.ENTITY_TYPES.getKey(entry.type));
            if (cap > 0 && entry.maxCount > cap && event.removeSpawnerData(entry)) {
                event.addSpawnerData(SCHOOLS.computeIfAbsent(entry,
                        key -> new SpawnerData(key.type, key.getWeight(), 1, cap)));
            } else {
                index++;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getDefaultResult()
                || event.getResult() != Event.Result.DEFAULT) return;
        if (limit(ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityType())) > 0
                && riverColumn(event.getLevel(), event.getPos())) event.setResult(Event.Result.ALLOW);
    }
}
