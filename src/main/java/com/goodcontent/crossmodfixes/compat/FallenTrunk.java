package com.goodcontent.crossmodfixes.compat;

import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.entity.FallingTreeEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

public final class FallenTrunk {
    public static final String CUTTER = "cross_mod_fixes:trunk_cutter";

    private FallenTrunk() {}

    public static List<ItemStack> place(FallingTreeEntity tree, List<ItemStack> drops) {
        if (!(tree.level() instanceof ServerLevel level) || !tree.getPersistentData().hasUUID(CUTTER)
                || level.captureBlockSnapshots || level.restoringBlockSnapshots
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return drops;
        var player = level.getPlayerByUUID(tree.getPersistentData().getUUID(CUTTER));
        var data = tree.getDestroyData();
        if (player == null || !player.mayBuild() || data.cutDir != Direction.DOWN
                || !data.toolDir.getAxis().isHorizontal() || data.trunkHeight < 2
                || data.trunkHeight > data.getNumBranches() || !data.basePos.equals(data.cutPos)) return drops;
        var cut = data.getBranchBlockState(0);
        if (cut == null || !(cut.getBlock() instanceof BranchBlock branch)) return drops;
        var log = branch.getPrimitiveLog().orElse(null);
        // The branch determines the wood, even when the cut generated no log items.
        if (!(log instanceof RotatedPillarBlock)) return drops;

        var line = line(tree.position(), data.toolDir, data.getBranchRadius(0), tree.getXRot(), tree.getYRot());
        var state = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, line.axis());
        List<Packet<ClientGamePacketListener>> updates = new ArrayList<>();
        for (var pos : line.alignedCells(data.trunkHeight)) {
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
                    || !canReplace(level.getBlockState(pos))
                    || !level.isUnobstructed(state, pos, CollisionContext.empty())) continue;
            if (placeCell(level, player, pos, state)) updates.add(new ClientboundBlockUpdatePacket(level, pos));
        }
        if (updates.isEmpty()) return drops;
        // DT removes the entity immediately, before the next chunk update flush. Give viewers
        // the replacement in the same tick so they don't render an empty landing site.
        level.getChunkSource().broadcast(tree, new ClientboundBundlePacket(updates));
        // DT drops leaves separately at motion start. Leave sticks and all other loot to its handler.
        return subtractPlacedLogs(drops, log.asItem(), updates.size());
    }

    public static boolean placeCell(ServerLevel level, Entity player, BlockPos pos, BlockState state) {
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots) return false;
        var snapshots = level.capturedBlockSnapshots;
        int first = snapshots.size();
        final var fallback = BlockSnapshot.create(level.dimension(), level, pos, Block.UPDATE_ALL);
        final boolean changed;
        level.captureBlockSnapshots = true;
        try {
            changed = level.setBlock(pos, state, Block.UPDATE_ALL);
        } catch (RuntimeException | Error failure) {
            level.captureBlockSnapshots = false;
            restorePlacement(level, detachSnapshots(snapshots, first, fallback));
            throw failure;
        } finally {
            level.captureBlockSnapshots = false;
        }
        boolean autoCaptured = snapshots.size() == first + 1 && snapshots.get(first).getPos().equals(pos);
        var captured = detachSnapshots(snapshots, first, fallback);
        if (!changed) return false;
        if (!autoCaptured) {
            restorePlacement(level, captured);
            // Fail closed if the pinned single-block operation no longer captured its snapshot.
            throw new IllegalStateException("Fallen trunk placement did not capture exactly one block at " + pos);
        }
        var before = captured.get(0);
        final boolean vetoed;
        try {
            vetoed = ForgeEventFactory.onBlockPlace(player, before, Direction.UP);
        } catch (RuntimeException | Error failure) {
            restorePlacement(level, captured);
            throw failure;
        }
        if (vetoed) {
            restorePlacement(level, captured);
            return false;
        }
        // Commit the deferred Forge/vanilla notifications only for an accepted placement.
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), before.getReplacedBlock(), level.getBlockState(pos), before.getFlag(), 512);
        return level.getBlockState(pos).is(state.getBlock());
    }

    private static List<BlockSnapshot> detachSnapshots(List<BlockSnapshot> snapshots, int first, BlockSnapshot fallback) {
        var owned = snapshots.subList(first, snapshots.size());
        var copy = new ArrayList<>(owned);
        owned.clear();
        if (copy.stream().noneMatch(snapshot -> snapshot.getPos().equals(fallback.getPos()))) copy.add(0, fallback);
        return copy;
    }

    private static void restorePlacement(ServerLevel level, List<BlockSnapshot> captured) {
        boolean restoring = level.restoringBlockSnapshots;
        level.restoringBlockSnapshots = true;
        try {
            for (int i = captured.size() - 1; i >= 0; i--) {
                var before = captured.get(i);
                if (before.getTag() != null) before.restore(true, false);
                else level.setBlock(before.getPos(), before.getReplacedBlock(), Block.UPDATE_KNOWN_SHAPE, 0);
            }
        } finally {
            level.restoringBlockSnapshots = restoring;
        }
    }

    static List<ItemStack> subtractPlacedLogs(List<ItemStack> drops, Item log, int placed) {
        var remaining = new ArrayList<ItemStack>(drops.size());
        for (var stack : drops) {
            if (placed <= 0 || !stack.is(log)) {
                remaining.add(stack);
                continue;
            }
            int used = Math.min(placed, stack.getCount());
            placed -= used;
            if (stack.getCount() > used) remaining.add(stack.copyWithCount(stack.getCount() - used));
        }
        return List.copyOf(remaining);
    }

    static boolean canReplace(BlockState state) {
        return state.isAir() || (state.canBeReplaced() && !state.isSolid() && !state.hasBlockEntity()
                && state.getFluidState().isEmpty());
    }

    record Line(Vec3 first, Vec3 step) {
        BlockPos cell(int index) { return BlockPos.containing(first.add(step.scale(index))); }
        Direction.Axis axis() { return Direction.getNearest(step.x, step.y, step.z).getAxis(); }

        // Only the grain snaps to an axis. Follow the rendered trunk from its cut end
        // to the tip; neighboring centres can land in the same cell on a diagonal.
        List<BlockPos> alignedCells(int height) {
            List<BlockPos> cells = new ArrayList<>();
            for (int i = 0; i < height; i++) {
                var pos = cell(i);
                if (cells.isEmpty() || !pos.equals(cells.get(cells.size() - 1))) cells.add(pos);
            }
            return cells;
        }
    }

    // DT 1.4.11 FalloverAnimationHandler.renderTransform: rotate about the cut's outer edge,
    // not the entity centre. The model origin is bottom-centre after its half-block X/Z shift.
    static Line line(Vec3 origin, Direction tool, int radius, float pitch, float yaw) {
        var offset = Vec3.atLowerCornerOf(tool.getNormal()).scale(radius / 16.0);
        double x = Math.toRadians(pitch), z = Math.toRadians(-yaw);
        double sinX = Math.sin(x), cosX = Math.cos(x), sinZ = Math.sin(z), cosZ = Math.cos(z);
        var step = new Vec3(-sinZ * cosX, cosZ * cosX, sinX);
        var rotated = new Vec3(offset.x * cosZ + offset.z * sinX * sinZ,
                offset.x * sinZ - offset.z * sinX * cosZ, offset.z * cosX);
        return new Line(origin.subtract(offset).add(rotated).add(step.scale(0.5)), step);
    }
}
