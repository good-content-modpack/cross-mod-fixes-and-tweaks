package com.goodcontent.crossmodfixes.compat.ae2;

import java.util.IdentityHashMap;
import java.util.function.ToDoubleFunction;

/** One set of pending native grid obligations for both the AE and Source budgets. */
public final class LinkedIdleReserve {
    private LinkedIdleReserve() {}

    public static double pending(long tick, long billedAt, double nativeDrain, double scaledUsage) {
        // Pinned AE2 only bills at end-tick when its unscaled drain (before channel usage) exceeds this floor.
        return tick != billedAt && nativeDrain > 0.0001 && scaledUsage > 0 ? scaledUsage : 0;
    }

    public static <T> double sum(Iterable<? extends T> grids, ToDoubleFunction<T> pending) {
        var seen = new IdentityHashMap<T, Boolean>();
        double result = 0;
        for (T grid : grids) if (seen.put(grid, true) == null) result += pending.applyAsDouble(grid);
        return result;
    }

    public static double workAfterReserve(double desired, double available, double reserve) {
        return Math.min(desired, Math.max(0, available - reserve));
    }
}
