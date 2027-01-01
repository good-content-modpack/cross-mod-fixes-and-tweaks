package com.goodcontent.crossmodfixes.client;

import static com.goodcontent.crossmodfixes.client.Dash.Direction.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class DashTest {
    private final Dash dash = new Dash();

    private void pair(Dash.Direction direction, long time) {
        dash.press(direction, time);
        dash.press(direction, time + 100);
    }

    @Test
    void onlyMatchingFreshPairsCountAndMenusClearPartialGestures() {
        dash.press(LEFT, 0);
        dash.press(BACK, 80);
        dash.press(RIGHT, 100);
        assertTrue(dash.idle());
        dash.press(RIGHT, 351);
        assertTrue(dash.idle());
        dash.reset();
        dash.press(RIGHT, 400);
        assertTrue(dash.idle());
        dash.press(RIGHT, 650);
        assertFalse(dash.idle());
        dash.reset();
        assertNull(dash.next(0, Dash.COST, false));
    }

    @Test
    void eachHeadingSlidesTwoBlocksDespiteTurningAndChargesOnlyOnTheFirstStep() {
        assertPath(LEFT, 0, 2, 0);
        assertPath(RIGHT, 0, -2, 0);
        assertPath(BACK, 0, 0, -2);
        assertPath(BACK, 90, 2, 0);
        assertPath(LEFT, 45, Math.sqrt(2), Math.sqrt(2));
        assertPath(RIGHT, -90, 0, 2);
    }

    private void assertPath(Dash.Direction direction, float yaw, double x, double z) {
        pair(direction, 0);
        var first = dash.next(yaw, Dash.COST, false);
        assertTrue(first.first());
        assertEquals(x, first.x() * 3, 1e-9);
        assertEquals(z, first.z() * 3, 1e-9);
        var paid = new Dash.Step(first.x(), first.z(), false);
        assertEquals(paid, dash.next(yaw + 90, 0, true));
        assertEquals(paid, dash.next(yaw - 90, 0, true));
        assertTrue(dash.idle());
        assertNull(dash.next(yaw, Dash.COST, false));
    }

    @Test
    void insufficientOrExhaustedNeverQueuesADelayedDash() {
        assertEquals(200, Dash.COST);
        pair(LEFT, 0);
        assertNull(dash.next(0, 199.99, false));
        assertNull(dash.next(0, Dash.COST, false));
        pair(BACK, 150);
        assertNull(dash.next(0, Dash.COST, true));
        assertNull(dash.next(0, Dash.COST, false));
    }

    @Test
    void collisionStopsRemainingTravelAndNewPairsHaveNoCooldownOrVelocityStacking() {
        pair(LEFT, 0);
        var first = dash.next(0, 3 * Dash.COST, false);
        dash.stop();
        assertNull(dash.next(0, 2 * Dash.COST, false));
        dash.press(LEFT, 120);
        assertTrue(dash.idle()); // the previous pair cannot contribute a third tap
        dash.press(LEFT, 180);
        assertEquals(first, dash.next(0, 2 * Dash.COST, false));
        pair(RIGHT, 200);
        var reverse = dash.next(0, Dash.COST, false);
        assertTrue(reverse.first());
        assertEquals(-first.x(), reverse.x(), 1e-9);
    }
}
