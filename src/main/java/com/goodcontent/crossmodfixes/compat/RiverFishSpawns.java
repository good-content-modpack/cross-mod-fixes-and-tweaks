package com.goodcontent.crossmodfixes.compat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Keep Dynamic Waters' river list and weights. Only repair the three fish whose
 * placement predicate requires two literal vanilla water blocks. */
public final class RiverFishSpawns {
    private static final ResourceLocation RIVER = new ResourceLocation("dynamicwaters", "river_water");
    private static final ResourceLocation WATER = new ResourceLocation("minecraft", "water");
    private static final Map<ResourceLocation, Integer> LIMITS = Map.of(
            new ResourceLocation("thalassophobia", "catfish"), 3,
            new ResourceLocation("thalassophobia", "megapiranha"), 2,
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
        return level != null && riverColumn(ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()),
                ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos.above()).getBlock()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void schools(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.WATER_CREATURE || !riverColumn(event.getLevel(), event.getPos())) return;
        for (var entry : List.copyOf(event.getSpawnerDataList())) {
            int cap = limit(ForgeRegistries.ENTITY_TYPES.getKey(entry.type));
            if (cap == 0 || entry.maxCount <= cap) continue;
            var small = SCHOOLS.computeIfAbsent(entry, key -> new SpawnerData(key.type, key.getWeight(), 1, cap));
            if (event.removeSpawnerData(entry)) event.addSpawnerData(small);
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
