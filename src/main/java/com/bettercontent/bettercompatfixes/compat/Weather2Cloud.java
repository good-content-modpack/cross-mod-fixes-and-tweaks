package com.bettercontent.bettercompatfixes.compat;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Only particles added to Weather2's cloud list opt into distant rendering. */
public interface Weather2Cloud {
    void better_compat_fixes$markCloud();
    boolean better_compat_fixes$isCloud();

    static AABB project(AABB box, Vec3 eye, float farPlane) {
        double x = (box.minX + box.maxX) * 0.5 - eye.x;
        double y = (box.minY + box.maxY) * 0.5 - eye.y;
        double z = (box.minZ + box.maxZ) * 0.5 - eye.z;
        float scale = scale(Math.sqrt(x * x + y * y + z * z), farPlane);
        if (scale == 1.0F) return box;
        return new AABB(
                eye.x + (box.minX - eye.x) * scale, eye.y + (box.minY - eye.y) * scale, eye.z + (box.minZ - eye.z) * scale,
                eye.x + (box.maxX - eye.x) * scale, eye.y + (box.maxY - eye.y) * scale, eye.z + (box.maxZ - eye.z) * scale);
    }

    // Leave room for the corners of tilted cloud quads before the vanilla far plane.
    static float scale(double distance, float farPlane) {
        float limit = farPlane * 0.8F;
        return limit > 0 && distance > limit ? (float) (limit / distance) : 1.0F;
    }
}
