package com.goodcontent.crossmodfixes.compat;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** In Control tests the origin chunk, but BlockCollisions also reads the shell around the mob. */
public final class InControlSpawnChunks {
    private InControlSpawnChunks() {}

    @FunctionalInterface
    public interface Resident {
        boolean test(int chunkX, int chunkZ);
    }

    public static boolean ready(AABB box, Resident resident) {
        // Match the 1.20.1 BlockCollisions cursor, including its epsilon at integer faces.
        int minX = (Mth.floor(box.minX - 1.0E-7) - 1) >> 4;
        int maxX = (Mth.floor(box.maxX + 1.0E-7) + 1) >> 4;
        int minZ = (Mth.floor(box.minZ - 1.0E-7) - 1) >> 4;
        int maxZ = (Mth.floor(box.maxZ + 1.0E-7) + 1) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!resident.test(x, z)) return false;
            }
        }
        return true;
    }
}
