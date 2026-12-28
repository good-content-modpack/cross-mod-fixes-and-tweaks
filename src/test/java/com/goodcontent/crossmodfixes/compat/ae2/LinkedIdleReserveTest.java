package com.goodcontent.crossmodfixes.compat.ae2;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LinkedIdleReserveTest {
    private static final class Grid {
        long billed = Long.MIN_VALUE;
        double pending(long tick) { return LinkedIdleReserve.pending(tick, billed, 1, 1); }
    }

    @Test void linkedWorkUsesSameReserveForSharedSourceAndLocalAE() {
        var first = new Grid();
        var second = new Grid();
        var linked = List.of(first, second, first);
        double reserve = LinkedIdleReserve.sum(linked, grid -> grid.pending(8));
        assertEquals(2, reserve);
        assertEquals(0, LinkedIdleReserve.workAfterReserve(1, 2, reserve));
        first.billed = 8;
        reserve = LinkedIdleReserve.sum(linked, grid -> grid.pending(8));
        assertEquals(1, reserve);
        assertEquals(0, LinkedIdleReserve.workAfterReserve(1, 1, reserve));
        assertEquals(1, LinkedIdleReserve.workAfterReserve(1, 2, reserve));
        second.billed = 8;
        assertEquals(0, LinkedIdleReserve.sum(linked, grid -> grid.pending(8)));
        assertEquals(2, LinkedIdleReserve.sum(linked, grid -> grid.pending(9)));
        assertEquals(0, LinkedIdleReserve.pending(8, 7, 0.0001, 20), "AE2 zero-idle probe is not a bill");
    }
}
