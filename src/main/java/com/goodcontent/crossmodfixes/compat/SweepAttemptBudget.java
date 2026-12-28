package com.goodcontent.crossmodfixes.compat;

final class SweepAttemptBudget {
    private long lastTick = Long.MIN_VALUE;

    boolean enter(long tick) {
        if (tick <= lastTick) return false;
        lastTick = tick;
        return true;
    }
}
