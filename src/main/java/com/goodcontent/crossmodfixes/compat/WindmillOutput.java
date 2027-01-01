package com.goodcontent.crossmodfixes.compat;

/** Weather2's ambient speed ranges from 1e-5 (calm) to 1 in the pack. */
public final class WindmillOutput {
    private WindmillOutput() {}

    // Sample once a second. Limit the change to a quarter of rated capacity;
    // quantize to avoid rebuilding a kinetic network for tiny weather changes.
    public static int next(int previous, float wind) {
        if (!Float.isFinite(wind)) return previous;
        int target = Math.round(Math.min(1f, Math.max(0f, wind)) * 32);
        if (previous == 0 && target == 1) return 0; // restart hysteresis
        return Math.max(previous - 8, Math.min(previous + 8, target));
    }
}
