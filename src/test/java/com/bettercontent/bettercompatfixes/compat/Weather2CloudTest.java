package com.bettercontent.bettercompatfixes.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Weather2CloudTest {
    @Test
    void projectionOnlyChangesDistantCullingCopy() {
        var eye = new net.minecraft.world.phys.Vec3(7, 60, -9);
        var box = new net.minecraft.world.phys.AABB(997, 55, -19, 1017, 65, 1);
        var projected = Weather2Cloud.project(box, eye, 500);
        assertEquals(407, projected.getCenter().x, 0.0001);
        assertEquals(8, projected.getXsize(), 0.0001);
        assertEquals(1007, box.getCenter().x);
        org.junit.jupiter.api.Assertions.assertSame(box, Weather2Cloud.project(box, eye, 1500));
    }

    @Test
    void nearbyCloudsKeepTheirDepth() {
        assertEquals(1.0F, Weather2Cloud.scale(0, 768));
        assertEquals(1.0F, Weather2Cloud.scale(512, 768));
    }

    @Test
    void stormVisibleAtTheEdgeAlsoFitsWhenFacingItDirectly() {
        // At 12 chunks a 950-block storm clears the far plane only at an angle without the fix.
        double far = 768;
        assertTrue(950 * Math.cos(Math.toRadians(42)) < far);
        for (double distance : new double[]{950, 3700, 4096}) {
            float scale = Weather2Cloud.scale(distance, (float) far);
            assertTrue(scale > 0 && distance * scale < far);
            assertEquals(64 / distance, (64 * scale) / (distance * scale), 1e-7);
        }
    }
}
