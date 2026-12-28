package com.goodcontent.crossmodfixes.client;

/** One edge-driven land latch; native key mapping is only its output while enabled. */
final class LandCrouchLatch {
    private boolean latched;
    private boolean keyWasDown;

    boolean latched() { return latched; }

    boolean update(boolean physicallyDown, boolean clear) {
        if (physicallyDown && !keyWasDown) latched = !latched;
        keyWasDown = physicallyDown;
        if (clear) latched = false;
        return latched;
    }

    void clearLatch() { latched = false; }

    void syncKey(boolean physicallyDown) { keyWasDown = physicallyDown; }

    void seed(boolean physicallyDown) {
        latched = false;
        keyWasDown = physicallyDown;
    }
}
