package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.LadderRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Apply after Quark's one-way result modifier. Its vanilla placement, water and slide paths remain native.
@Mixin(value = LadderBlock.class, priority = 900, remap = false)
public abstract class AnchoredLadderMixin {
    @Inject(method = {"canSurvive", "m_7898_"}, at = @At("HEAD"), cancellable = true, require = 1)
    private void bc$anchored(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        if (LadderRun.eligible(state)) ci.setReturnValue(LadderRun.anchored(level, pos, state));
    }

    @Inject(method = {"updateShape", "m_7417_"}, at = @At("HEAD"), cancellable = true, require = 1)
    private void bc$lostVerticalSupport(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                        BlockPos pos, BlockPos neighborPos, CallbackInfoReturnable<BlockState> ci) {
        if (!LadderRun.eligible(state)) return;
        var facing = state.getValue(LadderBlock.FACING);
        if (level instanceof ServerLevel server && (side.getAxis().isVertical() || side == facing.getOpposite())) {
            if (LadderRun.collapsing(server, pos, facing)) {
                if (state.getValue(LadderBlock.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
                ci.setReturnValue(state); // Batch owns this already-checked rung, including weak-backed survivors.
            } else if (!(side.getAxis().isVertical() && LadderRun.aligned(neighbor, facing))
                    && LadderRun.collapseDetached(server, pos, state)) {
                ci.setReturnValue(state.getFluidState().createLegacyBlock());
            }
        } else if (side.getAxis().isVertical() && !LadderRun.anchored(level, pos, state)) {
            ci.setReturnValue(state.getFluidState().createLegacyBlock());
        }
    }
}
