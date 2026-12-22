package com.bettercontent.bettercompatfixes.client;

/** Camera-space tool pose over one vanilla use interval. Never schedules another cut. */
record CuttingStroke(float x, float y, float roll) {
    static final int TICKS = 4;

    static CuttingStroke at(float ticks, boolean rightHanded) {
        float side = rightHanded ? 1 : -1;
        double phase = Math.PI * 2 * Math.max(0, Math.min(1, ticks / TICKS));
        // Trace a loop: reach across on the way down, draw the edge back through the input.
        float down = (float) (0.5 - 0.5 * Math.cos(phase));
        float reach = (float) Math.sin(phase);
        return new CuttingStroke(side * (0.145f - 0.075f * reach - 0.05f * down),
                -0.105f - 0.185f * down, side * (8 + 24 * down));
    }
}
