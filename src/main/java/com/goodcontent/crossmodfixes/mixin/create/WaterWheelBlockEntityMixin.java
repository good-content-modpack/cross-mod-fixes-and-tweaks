package com.goodcontent.crossmodfixes.mixin.create;

import com.goodcontent.crossmodfixes.compat.WaterWheelCurrent;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/** Shared by both Create wheel sizes. Only the server samples the current. */
@Mixin(targets = "com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity", remap = false)
public abstract class WaterWheelBlockEntityMixin extends GeneratingKineticBlockEntity {
    protected WaterWheelBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow public int flowScore;
    @Shadow protected abstract Direction.Axis getAxis();
    @Shadow protected abstract Set<BlockPos> getOffsetsToCheck();
    @Shadow public abstract void setFlowScoreAndUpdate(int score);

    @Inject(method = "determineAndApplyFlowScore", at = @At("HEAD"), cancellable = true)
    private void betterContentFixes$sampleCurrent(CallbackInfo callback) {
        callback.cancel();
        if (level == null || level.isClientSide) return;
        int score = WaterWheelCurrent.sample(level, worldPosition, getAxis(), getOffsetsToCheck(), flowScore);
        if (score != 0) award(AllAdvancements.WATER_WHEEL);
        setFlowScoreAndUpdate(score);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float base = super.calculateAddedStressCapacity();
        lastCapacityProvided = base * Math.min(2f, Math.abs((float) flowScore) / WaterWheelCurrent.NORMAL);
        return lastCapacityProvided;
    }
}
