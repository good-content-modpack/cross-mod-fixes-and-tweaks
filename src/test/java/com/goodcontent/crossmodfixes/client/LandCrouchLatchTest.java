package com.goodcontent.crossmodfixes.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LandCrouchLatchTest {
    @Test void aHeldKeyAcrossAPausedScreenDoesNotCreateAnEdge() {
        var latch = new LandCrouchLatch();
        assertTrue(latch.update(true, false));
        latch.syncKey(true);
        assertTrue(latch.update(true, false));
        assertTrue(latch.update(false, false));
        assertFalse(latch.update(true, false));
    }

    @Test void aReplacementLifeSeedsHeldKeyWithoutRetainingCrouch() {
        var latch = new LandCrouchLatch();
        assertTrue(latch.update(true, false));
        latch.seed(true);
        assertFalse(latch.update(true, false));
        assertFalse(latch.update(false, false));
        assertTrue(latch.update(true, false));
    }
    @Test void onePhysicalPressDoesNotFlipOnSeveralHeldOrReleasedTicks() {
        var latch = new LandCrouchLatch();
        assertTrue(latch.update(true, false));
        for (int tick = 0; tick < 5; tick++) assertTrue(latch.update(true, false));
        for (int tick = 0; tick < 5; tick++) assertTrue(latch.update(false, false));
        assertFalse(latch.update(true, false));
    }

    @Test void waterAndSprintClearWithoutRelatchingAHeldPress() {
        var latch = new LandCrouchLatch();
        assertTrue(latch.update(true, false));
        latch.seed(true);
        assertFalse(latch.update(true, false));
        assertFalse(latch.update(false, false));
        assertTrue(latch.update(true, false));
        assertFalse(latch.update(true, true));
        assertFalse(latch.update(true, false));
        assertTrue(ToggleSneakHandler.holdAfterWater(false, false, true));
        assertFalse(ToggleSneakHandler.holdAfterWater(true, false, true));
        assertFalse(ToggleSneakHandler.holdAfterWater(false, true, true));
        assertFalse(ToggleSneakHandler.holdAfterWater(false, false, false));
    }
}
