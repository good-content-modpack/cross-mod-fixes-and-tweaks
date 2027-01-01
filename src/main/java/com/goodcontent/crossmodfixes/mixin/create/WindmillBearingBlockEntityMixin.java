package com.goodcontent.crossmodfixes.mixin.create;

import com.goodcontent.crossmodfixes.compat.WindmillOutput;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import weather2.ServerTickHandler;

@Mixin(value = WindmillBearingBlockEntity.class, remap = false)
public abstract class WindmillBearingBlockEntityMixin extends MechanicalBearingBlockEntity {
    @Unique private int goodContent$wind = 32;

    protected WindmillBearingBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void goodContent$sampleWind(CallbackInfo ci) {
        if (level == null || level.isClientSide || !running || movedContraption == null
                || (level.getGameTime() + worldPosition.hashCode()) % 20 != 0) return;
        var weather = ServerTickHandler.getWeatherManagerFor(level);
        // Dimensions without Weather2 keep the normal sail rating.
        int next = weather == null ? 32 : WindmillOutput.next(goodContent$wind, weather.getWindManager().windSpeedGlobal);
        if (next == goodContent$wind) return;
        goodContent$wind = next;
        updateGeneratedRotation(); // handles both changed SU at steady RPM and zero-speed transitions
        setChanged();
    }

    @Override public float calculateAddedStressCapacity() {
        return lastCapacityProvided = super.calculateAddedStressCapacity() * (goodContent$wind / 32f);
    }

    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void goodContent$calm(CallbackInfoReturnable<Float> cir) {
        if (goodContent$wind == 0) cir.setReturnValue(0f);
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void goodContent$writeWind(CompoundTag tag, boolean client, CallbackInfo ci) {
        tag.putInt("GoodContentWind", goodContent$wind);
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void goodContent$readWind(CompoundTag tag, boolean client, CallbackInfo ci) {
        goodContent$wind = tag.contains("GoodContentWind") ? Math.max(0, Math.min(32, tag.getInt("GoodContentWind"))) : 32;
    }
}
