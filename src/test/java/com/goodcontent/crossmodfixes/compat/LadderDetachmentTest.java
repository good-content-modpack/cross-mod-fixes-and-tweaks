package com.goodcontent.crossmodfixes.compat;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LadderDetachmentTest {
    @Test void threeHundredRungsNeedOnlyOneScanAndOneBackingCheckEach() {
        var aligned = new AtomicInteger();
        var backing = new AtomicInteger();
        var plan = LadderRun.detached(BlockPos.ZERO, 0, 384, p -> {
            aligned.incrementAndGet();
            return p.getY() < 300;
        }, p -> {
            backing.incrementAndGet();
            return false;
        }, p -> fail("An unbacked rung cannot be an anchor"));
        assertEquals(300, aligned.get());
        assertEquals(300, backing.get());
        assertEquals(300, plan.checked().size());
        assertEquals(plan.checked(), plan.unsupported());
    }

    @Test void weakIntermediateRungDoesNotStopCollapseButGapDoes() {
        var weak = BlockPos.ZERO.above();
        var plan = LadderRun.detached(BlockPos.ZERO, 0, 5, p -> p.getY() != 3, weak::equals, p -> false);
        assertEquals(Set.of(BlockPos.ZERO, weak, weak.above()), plan.checked());
        assertEquals(Set.of(BlockPos.ZERO, weak.above()), plan.unsupported());
        var noPhysics = LadderRun.detached(BlockPos.ZERO, 0, 5, p -> p.getY() != 3, weak::equals, p -> true);
        assertTrue(noPhysics.unsupported().isEmpty(), "When physics is disabled the sturdy face is an anchor");
    }
}
