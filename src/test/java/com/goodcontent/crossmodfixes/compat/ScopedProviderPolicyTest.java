package com.goodcontent.crossmodfixes.compat;

import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScopedProviderPolicyTest {
    @Test void miningAbortIsAllowedBeforeLookingAtTheCurrentTool() {
        assertFalse(RealisticHandsCompat.requiresToolCheck(Action.ABORT));
        assertTrue(RealisticHandsCompat.requiresToolCheck(Action.START));
    }

    @Test void torqueNearZeroDoesNotChangeTheNumberOfWetPaddles() {
        assertEquals(8, WaterWheelCurrent.averageScore(1, 2, 1, 0));
        assertEquals(8, WaterWheelCurrent.averageScore(1.000002, 2, 1, 8));
        assertEquals(8, WaterWheelCurrent.averageScore(.999998, 2, 1, 8));
    }

    @Test void chipVelocityAlwaysLeavesTheCutFace() {
        for (var face : net.minecraft.core.Direction.values()) {
            for (double x : new double[]{0, 1}) for (double z : new double[]{0, 1}) {
                assertTrue(ChoppingParticles.velocity(face, x, z).dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(face.getNormal())) > 0,
                        face.toString());
            }
        }
    }

    @Test void nearestStratumSearchUsesBothSidesAndPrefersUpperOnEqualDistance() {
        assertEquals("below", NearestStratum.select(6, 2, i -> i == 1 ? "below" : i == 5 ? "above" : null));
        assertEquals("last", NearestStratum.select(5, 4, i -> i == 2 ? "last" : null));
        assertEquals("above", NearestStratum.select(5, 2, i -> i == 3 ? "above" : i == 1 ? "below" : null));
    }
}
