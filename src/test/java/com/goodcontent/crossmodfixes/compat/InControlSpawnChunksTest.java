package com.goodcontent.crossmodfixes.compat;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class InControlSpawnChunksTest {
    @Test void interiorNeedsOnlyItsOwnChunk() {
        var box = new AABB(1.01, -40, -14.99, 14.99, -38, -1.01);
        assertTrue(InControlSpawnChunks.ready(box, (x, z) -> x == 0 && z == -1));
        assertFalse(InControlSpawnChunks.ready(box, (x, z) -> false));
    }

    @Test void loadedOriginIsInsufficientAtTheCollisionShellCorner() {
        // The mob itself fits in (0, -1). The vanilla cursor also touches three neighbors.
        var box = new AABB(14, 60, -15, 15, 62, -14);
        var expected = Set.of(new ChunkPos(0, -1), new ChunkPos(1, -1), new ChunkPos(0, -2), new ChunkPos(1, -2));
        var visited = new HashSet<ChunkPos>();
        assertTrue(InControlSpawnChunks.ready(box, (x, z) -> visited.add(new ChunkPos(x, z))));
        assertEquals(expected, visited);
        for (var missing : expected) {
            assertFalse(InControlSpawnChunks.ready(box, (x, z) -> !missing.equals(new ChunkPos(x, z))));
        }
    }
}
