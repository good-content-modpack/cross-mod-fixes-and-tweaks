package com.goodcontent.crossmodfixes.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BackdropGeometryTest {
    @Test void shallowAndVerticalRaysHitWithinAShortProjection() {
        var plane = VoidBackdropRenderer.skyPlane(48, 7);
        assertTrue(plane.drop() > .05, "Straight-down depth is past the near clip");
        assertTrue(plane.drop() < 48, "Straight-down depth is before the far clip");
        assertTrue(plane.drop() / Math.tan(Math.toRadians(10)) < plane.radius());
        assertTrue(Math.sqrt(plane.radius() * plane.radius() * 2 + plane.drop() * plane.drop()) < 48);
        assertEquals(plane, VoidBackdropRenderer.skyPlane(48, 1000), "Altitude must not move the backdrop beyond the projection");
    }
}
