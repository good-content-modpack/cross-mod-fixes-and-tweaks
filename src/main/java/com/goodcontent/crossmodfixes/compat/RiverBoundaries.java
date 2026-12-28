package com.goodcontent.crossmodfixes.compat;

import com.AdamNew.dynamicwaters.HydrologyManager;
import com.AdamNew.dynamicwaters.HydrologyManager.RiverCarving;
import com.AdamNew.dynamicwaters.WatershedPath;
import com.AdamNew.dynamicwaters.terrain.WatershedLake;
import java.util.BitSet;
import java.util.IdentityHashMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Called exclusively by Dynamic Waters' Overworld generation pass. */
public final class RiverBoundaries {
    private RiverBoundaries() {}

    public static void capture(ChunkAccess chunk, RiverCarving[] cuts, int[] surface,
                               ChunkGenerator generator, RandomState random) {
        // Save generation evidence even while the reloadable policy is disabled.
        // WaterRenewal.promote owns tag admission, so capture never promotes a block.
        BitSet candidates = new BitSet();
        var lakes = new IdentityHashMap<WatershedLake, Boolean>();
        for (int i = 0; i < 256; i++) {
            RiverCarving cut = cuts[i];
            if (cut == null) continue;
            // A second channel can run *under* a lake or another river.
            if (cut.underRoof != Integer.MIN_VALUE && !cut.underWall) {
                band(candidates, i, cut.underBed, cut.underWater, chunk.getMinBuildHeight(), chunk.getMaxBuildHeight());
            }
            if (!cut.modifies || cut.isWatershedWall || cut.oxbow || surface[i] != cut.waterLevel) continue;
            if (cut.isLake) {
                int x = chunk.getPos().getMinBlockX() + (i & 15);
                int z = chunk.getPos().getMinBlockZ() + (i >> 4);
                WatershedLake lake = HydrologyManager.findLake(x, z, generator, chunk, random, true);
                if (lake == null || !lakes.computeIfAbsent(lake, l -> feedsRiver(l, generator, random))) continue;
            } else if (!cut.isMainRiverWater && !cut.isMountainRiver && !cut.deltaWater) continue;
            band(candidates, i, cut.targetY, cut.waterLevel, chunk.getMinBuildHeight(), chunk.getMaxBuildHeight());
        }
        WaterRenewal.capture(chunk, candidates);
    }

    static void band(BitSet bits, int column, int bed, int top, int min, int max) {
        if (bed >= top || bed < min - 1 || top >= max) return;
        for (int y = bed + 1; y <= top; y++) bits.set(((y - min) << 8) | column);
    }

    // DW stores nodes from outlet to head. Require a carved path leaving the
    // lake downhill; an inlet alone does not make a terminal lake renewable.
    private static boolean feedsRiver(WatershedLake lake, ChunkGenerator generator, RandomState random) {
        for (WatershedPath path : HydrologyManager.mountainPathsIn((int) Math.floor(lake.minX),
                (int) Math.floor(lake.minZ), (int) Math.ceil(lake.maxX), (int) Math.ceil(lake.maxZ),
                0, generator, random)) {
            if (downhillOutlet(path.validNodeCount, path.segmentsY, lake.waterY,
                    i -> lake.inside(path.segmentsX[i], path.segmentsZ[i]))
                    && HydrologyManager.carvedRiver(path, generator, random)) return true;
        }
        return false;
    }

    static boolean downhillOutlet(int size, int[] heights, int waterY, java.util.function.IntPredicate inside) {
        boolean lowerOutside = false;
        for (int i = 0; i < size; i++) {
            int y = heights[i];
            if (y > waterY) break;
            if (!inside.test(i)) lowerOutside |= y < waterY;
            else if (lowerOutside && y == waterY) return true;
        }
        return false;
    }
}
