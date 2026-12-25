package com.goodcontent.crossmodfixes.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FallenTrunkTest {
    @Test void horizontalFallsLeaveTheStumpBehindOnAllFourSides() {
        var stump = new BlockPos(-23, 67, -11);
        for (Direction tool : Direction.Plane.HORIZONTAL) {
            var line = FallenTrunk.line(Vec3.atBottomCenterOf(stump), tool, 8,
                    -90 * tool.getStepZ(), -90 * tool.getStepX());
            assertEquals(tool.getAxis(), line.axis());
            for (int i = 0; i < 9; i++) assertEquals(stump.relative(tool.getOpposite(), i + 1), line.cell(i));
        }
    }

    @Test void tiltedTrunkCentresMatchTheRenderMatrixIncludingRadiusAndFallingOrigin() {
        var origin = new Vec3(8.5, 61.75, -12.5);
        for (Direction tool : Direction.Plane.HORIZONTAL) for (int radius : new int[]{3, 8, 15}) {
            int pitch = -67 * tool.getStepZ(), yaw = -67 * tool.getStepX();
            var line = FallenTrunk.line(origin, tool, radius, pitch, yaw);
            double x = tool.getStepX() * radius / 16.0, z = tool.getStepZ() * radius / 16.0;
            var model = new Matrix4d().translation(origin.x, origin.y, origin.z).translate(-x, 0, -z)
                    .rotateZ(Math.toRadians(-yaw)).rotateX(Math.toRadians(pitch))
                    .translate(x, 0, z).translate(-0.5, 0, -0.5);
            for (int i = 0; i < 12; i++) {
                var centre = model.transformPosition(new Vector3d(0.5, i + 0.5, 0.5));
                assertEquals(BlockPos.containing(centre.x, centre.y, centre.z), line.cell(i));
            }
        }
    }
}
