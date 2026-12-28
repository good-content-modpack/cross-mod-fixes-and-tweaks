package com.goodcontent.crossmodfixes.api.event;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SleepTimelapseEventTest {
    @Test void snapshotsMutablePositionAndPreservesAbsentPosition() {
        var source = new BlockPos.MutableBlockPos(1, 2, 3);
        var snapshot = SleepTimelapseEvent.immutablePosition(source);
        source.set(5, 6, 7);
        assertEquals(new BlockPos(1, 2, 3), snapshot);
        assertNull(SleepTimelapseEvent.immutablePosition(null));
    }
}
