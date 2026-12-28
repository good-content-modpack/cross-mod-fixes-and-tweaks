package com.goodcontent.crossmodfixes.client.starcatcher;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RodTipsTest {
    @Test void removesTheViewButKeepsTheAnimatedHandAndModelTransforms() {
        var tips = new RodTips.Frames<Object, Object>();
        var player = new Object();
        var rod = new Object();
        var camera = new Vec3(10_000_000, 64, -500);
        var view = new Matrix4f().rotateY(0.7f).rotateX(-0.3f);
        tips.begin(view, camera);
        // The level renderer mutates this same matrix while drawing the player.
        view.translate(1, 2, 3).rotateZ((float) (Math.PI / 2)).scale(0.5f);
        tips.capture(player, rod, view);
        var offset = tips.lookup(player, rod).subtract(camera);
        assertEquals(1 - 7.5 / 32, offset.x, 1e-5);
        assertEquals(2 + 6.5 / 32, offset.y, 1e-5);
        assertEquals(3, offset.z, 1e-5);
    }

    @Test void bobberDrawnFirstCanOnlyReuseTheSamePlayersSameRodForOneFrame() {
        var tips = new RodTips.Frames<String, String>();
        var identity = new Matrix4f();
        tips.begin(identity, Vec3.ZERO);
        assertNull(tips.lookup("player", "rod"));
        tips.capture("player", "rod", identity);
        var first = tips.lookup("player", "rod");
        assertNotNull(first);
        tips.begin(identity, new Vec3(1, 0, 0));
        assertSame(first, tips.lookup("player", "rod"));
        assertNull(tips.lookup(new String("player"), "rod"));
        assertNull(tips.lookup("player", new String("rod")));
        tips.capture("player", "rod", identity);
        assertEquals(first.add(1, 0, 0), tips.lookup("player", "rod"));
        tips.begin(identity, Vec3.ZERO);
        tips.begin(identity, Vec3.ZERO);
        assertNull(tips.lookup("player", "rod"));
    }

    @Test void firstPersonTipReprojectsIntoTheNextCameraForOnlyOneFrame() {
        var tips = new RodTips.Frames<String, String>();
        var hand = new Matrix4f().perspective(1.1f, 1.6f, 0.05f, 100);
        var world = new Matrix4f().perspective(1.5f, 1.6f, 0.05f, 500);
        var view = new Matrix4f().rotateY(0.8f);
        var camera = new Vec3(1234, 64, -200);
        tips.begin(new Matrix4f(), Vec3.ZERO);
        tips.captureHand("player", "rod", new Matrix4f().translation(0, 0, -1), hand);
        assertNull(tips.lookupHand("player", "rod", world));
        tips.begin(view, camera);
        assertNull(tips.lookup("player", "rod"));
        assertNull(tips.lookupHand("peer", "rod", world));
        assertNull(tips.lookupHand("player", "other", world));
        var offset = tips.lookupHand("player", "rod", world).subtract(camera);
        var screen = new Matrix4f(world).mul(view).transformProject(offset.toVector3f());
        assertEquals(hand.m00() * 6.5 / 16, screen.x, 1e-5);
        assertEquals(hand.m11() * 7.5 / 16, screen.y, 1e-5);
        tips.begin(view, camera);
        assertNull(tips.lookupHand("player", "rod", world));
    }

    @Test void oculusHandDepthCompressionDoesNotPullTheLineTowardTheNearPlane() {
        var tips = new RodTips.Frames<String, String>();
        var hand = new Matrix4f().scaling(1, 1, 0.125f).perspective(1.1f, 1.6f, 0.05f, 100);
        var world = new Matrix4f().perspective(1.5f, 1.6f, 0.05f, 500);
        tips.begin(new Matrix4f(), Vec3.ZERO);
        tips.captureHand("player", "rod", new Matrix4f().translation(0, 0, -1), hand);
        tips.begin(new Matrix4f(), Vec3.ZERO);
        var tip = tips.lookupHand("player", "rod", world);
        assertNotNull(tip);
        assertEquals(-1, tip.z, 1e-5);
        var screen = world.transformProject(tip.toVector3f());
        assertEquals(hand.m00() * 6.5 / 16, screen.x, 1e-5);
        assertEquals(hand.m11() * 7.5 / 16, screen.y, 1e-5);
    }

    @Test void singularWorldTransformCannotPublishANonfiniteTipOrReuseOldPose() {
        var tips = new RodTips.Frames<String, String>();
        var identity = new Matrix4f();
        tips.begin(identity, Vec3.ZERO);
        tips.capture("player", "rod", identity);
        tips.begin(new Matrix4f().scaling(0), Vec3.ZERO);
        assertNotNull(tips.lookup("player", "rod"));
        tips.capture("player", "rod", identity);
        assertNull(tips.lookup("player", "rod"));
    }

    @Test void changingRodsAndLoggingOutInvalidateOldPositions() {
        var tips = new RodTips.Frames<String, String>();
        var identity = new Matrix4f();
        tips.begin(identity, Vec3.ZERO);
        tips.capture("player", "main", identity);
        tips.capture("peer", "other", identity);
        tips.begin(identity, Vec3.ZERO);
        tips.capture("player", "off", identity);
        assertNull(tips.lookup("player", "main"));
        assertNotNull(tips.lookup("player", "off"));
        assertNotNull(tips.lookup("peer", "other"));
        tips.clear();
        assertNull(tips.lookup("player", "off"));
        assertNull(tips.lookup("peer", "other"));
    }
}
