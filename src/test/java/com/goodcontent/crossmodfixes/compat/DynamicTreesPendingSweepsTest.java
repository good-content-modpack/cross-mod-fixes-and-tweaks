package com.goodcontent.crossmodfixes.compat;

import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class DynamicTreesPendingSweepsTest {
    @Test void unavailableLevelDoesNotBlockOtherLevelsOrLeakIntoReplacementWorld() {
        var queues = new DynamicTreesUnsupportedTreeFallover.PendingSweeps<Object>();
        var first = new Object();
        var second = new Object();
        var replacement = new Object();
        var one = new ChunkPos(-1, 3);
        var two = new ChunkPos(2, 5);
        queues.offer(first, one);
        queues.offer(second, one);
        queues.offer(second, one);
        queues.offer(second, two);
        assertEquals(one, queues.poll(second));
        queues.clear(first);
        assertNull(queues.poll(first));
        assertNull(queues.poll(replacement));
        assertEquals(two, queues.poll(second));
        assertNull(queues.poll(second));
    }
}
