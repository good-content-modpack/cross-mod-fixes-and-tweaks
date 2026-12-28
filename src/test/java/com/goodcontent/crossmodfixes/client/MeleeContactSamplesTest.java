package com.goodcontent.crossmodfixes.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MeleeContactSamplesTest {
    @Test void nextStrikeTracksTheActualComboAndNewHeldMoveset() {
        assertEquals(0, MeleeContactSamples.nextIndex(3, 0, false));
        assertEquals(2, MeleeContactSamples.nextIndex(6, 2, false));
        assertEquals(-1, MeleeContactSamples.nextIndex(3, 2, false)); // old counter after swap
        assertEquals(4, MeleeContactSamples.nextIndex(6, 0, true)); // native dash, not the air attack
    }

    @Test void checksInteriorContactAndLastShapeRatherThanJustTheEndpointsOrFirstCollider() {
        var preview = new MeleeContactSamples();
        assertTrue(preview.hits(.01f, .05f, 1, 3, 3, (shape, time) ->
                shape == 1 && Math.abs(time - .03f) < .00001f));
        assertTrue(preview.hits(.07f, .13f, 2, 2, 4, (shape, time) -> shape == 1 && time == .13f));
        assertFalse(preview.hits(.02f, .04f, 1, 3, 3, (shape, time) -> time < .02f || time > .04f));
    }

    @Test void exactShapeIndicesAndFinalContactTimeAreNotRoundedAway() {
        var checked = new java.util.ArrayList<Integer>();
        assertFalse(new MeleeContactSamples().hits(.01f, .05f, 1, 23, 23, (shape, time) -> {
            checked.add(shape);
            return false;
        }));
        assertEquals(java.util.stream.IntStream.range(0, 23).boxed().toList(), checked);
        assertTrue(new MeleeContactSamples().hits(.01f, .05f, 1, 1, 1, (shape, time) -> time == .05f));
    }

    @Test void epicPickMatchesPerspectiveAndStrictReachFallback() {
        assertEquals("native", EpicCrosshairPick.select("native", "camera", false, 0, 16));
        assertEquals("native", EpicCrosshairPick.select("native", null, true, 0, 16));
        assertEquals("native", EpicCrosshairPick.select("native", "camera", true, 16, 16));
        assertEquals("camera", EpicCrosshairPick.select("native", "camera", true, 15.9, 16));
    }

    @Test void degenerateContactIsCheckedButMalformedWindowsCannotRunAway() {
        var preview = new MeleeContactSamples();
        assertTrue(preview.hits(.1f, .1f, 1, 1, 1, (shape, time) -> time == .1f));
        assertFalse(preview.hits(0, 1, Float.NaN, 1, 1, (s, t) -> fail()));
        assertFalse(preview.hits(1, 0, 1, 1, 1, (s, t) -> fail()));
        int[] checks = {0};
        assertFalse(preview.hits(0, Float.MAX_VALUE, 1, 1, Integer.MAX_VALUE, (s, t) -> { checks[0]++; return false; }));
        assertTrue(checks[0] > 0 && checks[0] <= 256);
    }
}
