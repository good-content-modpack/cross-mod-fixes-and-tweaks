package com.goodcontent.crossmodfixes.client;

/** One pair of physical key presses buys one short, fixed-heading slide. */
final class Dash {
    static final int COST = com.goodcontent.crossmodfixes.compat.stamina.StaminaUnits.DASH_COST;
    private static final int WINDOW_MS = 250;
    private static final int TICKS = 3;
    private static final double SPEED = 2.0 / TICKS;

    enum Direction { LEFT, BACK, RIGHT }
    record Step(double x, double z, boolean first) {}

    private Direction last, pending;
    private long lastPress;
    private double dx, dz;
    private int remaining;

    void press(Direction direction, long now) {
        if (direction == last && now - lastPress <= WINDOW_MS) {
            pending = direction;
            last = null;
        } else {
            last = direction;
        }
        lastPress = now;
    }

    boolean idle() {
        return pending == null && remaining == 0;
    }

    Step next(float yaw, double stamina, boolean exhausted) {
        if (pending != null) {
            if (!exhausted && stamina >= COST) {
                double radians = Math.toRadians((double) yaw + switch (pending) {
                    case LEFT -> -90;
                    case BACK -> 180;
                    case RIGHT -> 90;
                });
                dx = -Math.sin(radians) * SPEED;
                dz = Math.cos(radians) * SPEED;
                remaining = TICKS;
            }
            pending = null;
        }
        if (remaining == 0) return null;
        return new Step(dx, dz, remaining-- == TICKS);
    }

    void stop() {
        remaining = 0;
    }

    void reset() {
        last = pending = null;
        stop();
    }
}
