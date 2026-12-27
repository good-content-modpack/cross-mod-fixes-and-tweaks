package com.goodcontent.crossmodfixes.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FallenTrunkTest {
    @org.junit.jupiter.api.Test
    void spendsOnlyMatchingLogsActuallyPlacedWithoutMutatingPayload() {
        net.minecraft.SharedConstants.tryDetectVersion();
        try {
            net.minecraft.server.Bootstrap.bootStrap();
        } catch (ExceptionInInitializerError error) {
            if (java.util.stream.Stream.iterate((Throwable) error, java.util.Objects::nonNull, Throwable::getCause)
                    .noneMatch(cause -> cause instanceof NoSuchMethodException && cause.getMessage() != null
                            && cause.getMessage().startsWith("net.minecraftforge.network.NetworkEvent"))) throw error;
        }
        var oak = net.minecraft.world.item.Items.OAK_LOG;
        var stack = new net.minecraft.world.item.ItemStack(oak, 2);
        var rest = new net.minecraft.world.item.ItemStack(oak, 7);
        rest.getOrCreateTag().putString("fixture", "keep");
        var sticks = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 2);
        var payload = java.util.List.of(stack, sticks, rest);
        var remaining = FallenTrunk.subtractPlacedLogs(payload, oak, 3);
        org.junit.jupiter.api.Assertions.assertEquals(2, remaining.size());
        org.junit.jupiter.api.Assertions.assertSame(sticks, remaining.get(0));
        org.junit.jupiter.api.Assertions.assertEquals(6, remaining.get(1).getCount());
        org.junit.jupiter.api.Assertions.assertEquals("keep", remaining.get(1).getOrCreateTag().getString("fixture"));
        org.junit.jupiter.api.Assertions.assertEquals(2, stack.getCount());
        org.junit.jupiter.api.Assertions.assertEquals(7, rest.getCount());
    }

    @Test void horizontalFallsLeaveTheStumpBehindOnAllFourSides() {
        var stump = new BlockPos(-23, 67, -11);
        for (Direction tool : Direction.Plane.HORIZONTAL) {
            var line = FallenTrunk.line(Vec3.atBottomCenterOf(stump), tool, 8,
                    -90 * tool.getStepZ(), -90 * tool.getStepX());
            assertEquals(tool.getAxis(), line.axis());
            for (int i = 0; i < 9; i++) assertEquals(stump.relative(tool.getOpposite(), i + 1), line.cell(i));
        }
    }

    @Test void tiltedLogsFollowTheCutEndAndRiseOverTheLedgeWithAlignedGrain() {
        var origin = new Vec3(-22.5, 160, -10.5);
        for (Direction tool : Direction.Plane.HORIZONTAL) {
            var line = FallenTrunk.line(origin, tool, 8, -73 * tool.getStepZ(), -73 * tool.getStepX());
            var row = line.alignedCells(8);
            assertEquals(8, row.size());
            assertEquals(tool.getAxis(), line.axis());
            assertEquals(line.cell(0), row.get(0));
            assertEquals(line.cell(7), row.get(7));
            int[] rise = {0, 0, 1, 1, 1, 2, 2, 2};
            for (int i = 0; i < row.size(); i++) {
                assertEquals(BlockPos.containing(origin).relative(tool.getOpposite(), i + 1).above(rise[i]), row.get(i));
            }
        }
    }

    @Test void shorterProjectionDoesNotRepeatCellsOrExtendTheTip() {
        var line = FallenTrunk.line(new Vec3(0.5, 64, 0.5), Direction.WEST, 8, 0, 50);
        var row = line.alignedCells(12);
        assertEquals(line.cell(4), line.cell(5));
        assertEquals(11, row.size());
        assertEquals(row.size(), row.stream().distinct().count());
        assertEquals(line.cell(0), row.get(0));
        assertEquals(line.cell(11), row.get(row.size() - 1));
        for (int i = 0; i < 12; i++) assertTrue(row.contains(line.cell(i)));
    }

    @Test void tiltedTrunkCentresMatchTheRenderMatrixIncludingRadiusAndFallingOrigin() {
        var origin = new Vec3(8.5, 61.75, -12.5);
        for (int angle : new int[]{0, 7, 24, 45, 67, 88, 103})
        for (Direction tool : Direction.Plane.HORIZONTAL) for (int radius : new int[]{3, 8, 15}) {
            int pitch = -angle * tool.getStepZ(), yaw = -angle * tool.getStepX();
            var line = FallenTrunk.line(origin, tool, radius, pitch, yaw);
            double x = tool.getStepX() * radius / 16.0, z = tool.getStepZ() * radius / 16.0;
            var model = new Matrix4d().translation(origin.x, origin.y, origin.z).translate(-x, 0, -z)
                    .rotateZ(Math.toRadians(-yaw)).rotateX(Math.toRadians(pitch))
                    .translate(x, 0, z).translate(-0.5, 0, -0.5);
            var expected = new java.util.LinkedHashSet<BlockPos>();
            for (int i = 0; i < 12; i++) {
                var centre = model.transformPosition(new Vector3d(0.5, i + 0.5, 0.5));
                var pos = BlockPos.containing(centre.x, centre.y, centre.z);
                assertEquals(pos, line.cell(i));
                expected.add(pos);
            }
            assertEquals(java.util.List.copyOf(expected), line.alignedCells(12));
        }
    }
}
