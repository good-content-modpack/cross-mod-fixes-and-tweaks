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
            // setBlock alone doesn't emit the placement event used by RBP and protection mods.
            var before = BlockSnapshot.create(level.dimension(), level, pos);
            if (!level.setBlock(pos, state, Block.UPDATE_ALL)) continue;
            if (ForgeEventFactory.onBlockPlace(player, before, Direction.UP)) {
                before.restore(true, false);
            } else {
                updates.add(new ClientboundBlockUpdatePacket(level, pos));
            }
        }
        if (updates.isEmpty()) return drops;
        // DT removes the entity immediately, before the next chunk update flush. Give viewers
        // the replacement in the same tick so they don't render an empty landing site.
        level.getChunkSource().broadcast(tree, new ClientboundBundlePacket(updates));
        // DT drops leaves separately at motion start. Leave sticks and all other loot to its handler.
        return drops.stream().filter(stack -> !stack.is(log.asItem())).toList();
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
