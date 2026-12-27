package com.goodcontent.crossmodfixes.compat;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static com.goodcontent.crossmodfixes.compat.WaterWheelCurrent.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaterWheelCurrentTest {
    @Test void matchesCreateRotationForBothSizesAndEveryAxis() {
        for (Direction.Axis axis : Direction.Axis.values()) {
            Vec3 axle = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
            for (Direction side : Direction.values()) {
                if (side.getAxis() == axis) continue;
                for (int size : new int[]{1, 2}) {
                    Vec3 radius = Vec3.atLowerCornerOf(side.getNormal()).scale(size);
                    // Create 6.0.8 uses this tangent to decide the sign of its flow score.
                    Vec3 forward = VecHelper.rotate(radius.normalize(), 90, axis);
                    assertEquals(NORMAL, score(torque(axle, radius, forward), -NORMAL));
                    assertEquals(-NORMAL, score(torque(axle, radius, forward.reverse()), NORMAL));
                    assertEquals(-NORMAL, score(torque(axle, radius.reverse(), forward), NORMAL));
                }
            }
        }
    }

    @Test void directionAndWaterfalls() {
        Vec3 axle = new Vec3(0, 0, 1);
        Vec3 below = new Vec3(0, -2, 0);
        Vec3 east = new Vec3(1, 0, 0);
        assertEquals(1, torque(axle, below, east));
        assertEquals(0, torque(axle, below, axle));
        assertEquals(0, torque(axle, below, Vec3.ZERO));
        assertEquals(-2, torque(axle, east, below));
        assertEquals(0, torque(axle, below, east) + torque(axle, below.reverse(), east));
    }

    @Test void stepsFilterWobbleButStopAndReverseImmediately() {
        assertEquals(0, score(0, NORMAL));
        assertEquals(0, score(Double.NaN, NORMAL));
        assertEquals(4, score(.25, 0));
        assertEquals(NORMAL, score(1.04, NORMAL));
        assertEquals(-NORMAL, score(-1, NORMAL));
        assertEquals(2 * NORMAL, score(9, NORMAL));
        assertEquals(-2 * NORMAL, score(-9, 0));
    }

    @Test void weatherScalesOnlyExistingDrive() {
        assertEquals(1, weatherFactor(0, 0, .5, 1));
        assertEquals(1.5, weatherFactor(1, 0, .5, 1));
        assertEquals(2, weatherFactor(1, 1, .5, 1));
        assertEquals(0, score(0 * weatherFactor(1, 1, .5, 1), 0));
    }
}
