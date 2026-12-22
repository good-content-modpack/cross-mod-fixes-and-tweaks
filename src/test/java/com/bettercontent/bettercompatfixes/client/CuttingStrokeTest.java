package com.bettercontent.bettercompatfixes.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CuttingStrokeTest {
    @Test
    void oneSmoothDownstrokeAndRecoveryPerUse() {
        var start = CuttingStroke.at(0, true);
        var bottom = CuttingStroke.at(2, true);
        assertEquals(start, CuttingStroke.at(4, true));
        assertEquals(start, CuttingStroke.at(5, true));
        assertTrue(bottom.y() < start.y() - 0.15f);
        assertTrue(CuttingStroke.at(1, true).x() < CuttingStroke.at(3, true).x());
        for (int i = 1; i <= 64; i++) {
            float t = i / 16f;
            var previous = CuttingStroke.at(t - 1 / 16f, true);
            var current = CuttingStroke.at(t, true);
            assertTrue(t <= 2 ? current.y() < previous.y() : current.y() > previous.y());
            var mirrored = CuttingStroke.at(t, false);
            assertEquals(-current.x(), mirrored.x());
            assertEquals(-current.roll(), mirrored.roll());
            assertEquals(current.y(), mirrored.y());
        }
    }
}
