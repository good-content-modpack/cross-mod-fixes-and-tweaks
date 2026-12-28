package com.goodcontent.crossmodfixes.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SweepAttemptBudgetTest {
    @Test void duplicateCallbacksCannotConsumeMoreThanOneSoilTrialPerTick() {
        var budget = new SweepAttemptBudget();
        for (long tick = 200; tick < 500; tick++) {
            assertTrue(budget.enter(tick));
            assertFalse(budget.enter(tick));
            assertFalse(budget.enter(tick - 1));
        }
    }
}
