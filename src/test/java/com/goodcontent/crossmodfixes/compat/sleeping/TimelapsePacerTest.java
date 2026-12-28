package com.goodcontent.crossmodfixes.compat.sleeping;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimelapsePacerTest {
    @AfterEach
    void reset() {
        TimelapsePacer.resetForTest();
    }

    @Test
    void eightHundredTpsUsesOnePointTwoFiveMillisecondIntervals() {
        AtomicLong now = new AtomicLong(10_000L);
        AtomicLong parked = new AtomicLong();
        TimelapsePacer.pace(true, 800, now::get, nanos -> {
            parked.addAndGet(nanos);
            now.addAndGet(nanos);
        });
        TimelapsePacer.pace(true, 800, now::get, nanos -> {
            parked.addAndGet(nanos);
            now.addAndGet(nanos);
        });
        assertEquals(2_500_000L, parked.get());
    }

    @Test
    void inactiveTickResetsTheDeadline() {
        AtomicLong now = new AtomicLong();
        var waits = new java.util.ArrayList<Long>();
        java.util.function.LongConsumer park = amount -> { waits.add(amount); now.addAndGet(amount); };
        TimelapsePacer.pace(true, 800, now::get, park);
        TimelapsePacer.pace(false, 800, now::get, park);
        now.addAndGet(500_000L);
        TimelapsePacer.pace(true, 800, now::get, park);
        assertEquals(java.util.List.of(1_250_000L, 1_250_000L), waits);
    }

    @Test
    void earlyWakeReusesDeadlineAndWorkReducesTheNextWait() {
        AtomicLong now = new AtomicLong();
        var waits = new java.util.ArrayList<Long>();
        java.util.function.LongConsumer park = amount -> {
            waits.add(amount);
            now.addAndGet(waits.size() == 1 ? 500_000L : amount);
        };
        TimelapsePacer.pace(true, 800, now::get, park);
        now.addAndGet(400_000L);
        TimelapsePacer.pace(true, 800, now::get, park);
        assertEquals(java.util.List.of(1_250_000L, 750_000L, 850_000L), waits);
    }

    @Test
    void sustainedOverrunsNeverPayAnExtraSleepInterval() {
        AtomicLong now = new AtomicLong();
        var waits = new java.util.ArrayList<Long>();
        java.util.function.LongConsumer park = amount -> { waits.add(amount); now.addAndGet(amount); };
        TimelapsePacer.pace(true, 800, now::get, park);
        for (int i = 0; i < 3; i++) {
            now.addAndGet(3_000_000L);
            TimelapsePacer.pace(true, 800, now::get, park);
        }
        assertEquals(java.util.List.of(1_250_000L), waits);
        now.addAndGet(250_000L);
        TimelapsePacer.pace(true, 800, now::get, park);
        assertEquals(java.util.List.of(1_250_000L, 1_000_000L), waits);
    }

    @Test
    void interruptionDoesNotSpinAndDoesNotClearInterruptStatus() {
        try {
            Thread.currentThread().interrupt();
            TimelapsePacer.pace(true, 800, () -> 0L,
                    ignored -> org.junit.jupiter.api.Assertions.fail("interrupted thread must not park"));
            org.junit.jupiter.api.Assertions.assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
