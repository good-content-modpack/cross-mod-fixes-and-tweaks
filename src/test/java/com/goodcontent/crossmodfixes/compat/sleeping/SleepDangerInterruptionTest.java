package com.goodcontent.crossmodfixes.compat.sleeping;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class SleepDangerInterruptionTest {
    @Test
    void onlyRealAcceptedDamageInterruptsACapturedSleeper() {
        assertTrue(SleepDangerInterruption.damageLanded(true, 20, 17, 0, 0));
        assertTrue(SleepDangerInterruption.damageLanded(true, 20, 20, 4, 1));
        assertFalse(SleepDangerInterruption.damageLanded(false, 20, 17, 0, 0));
        assertFalse(SleepDangerInterruption.damageLanded(true, 20, 20, 0, 0));
    }

    @Test
    void onlyAnActiveTimelapseWithAdmittedImmediateDangerStops() {
        assertTrue(SleepDangerInterruption.shouldInterrupt(true, true));
        assertFalse(SleepDangerInterruption.shouldInterrupt(false, true));
        assertFalse(SleepDangerInterruption.shouldInterrupt(true, false));
    }

    @Test
    void ordinarySimulationSignalsAreNotDanger() {
        assertFalse(SleepDangerInterruption.shouldInterrupt(true, false));
    }
}
