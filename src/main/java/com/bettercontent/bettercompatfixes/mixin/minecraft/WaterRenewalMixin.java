package com.bettercontent.bettercompatfixes.mixin.minecraft;

import com.bettercontent.bettercompatfixes.compat.WaterRenewal;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FlowingFluid.class, remap = false)
public abstract class WaterRenewalMixin {
    // Forge checks each contributing neighbor. Restrict the destination instead,
    // retaining the normal source count, support check, gamerule and other vetoes.
    @ModifyExpressionValue(method = {"getNewLiquid", "m_76035_"}, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/ForgeEventFactory;canCreateFluidSource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z"))
    private boolean bettercontent$allowRenewal(boolean allowed, Level level, BlockPos destination) {
        if (!allowed || !((Object) this instanceof WaterFluid) || !(level instanceof ServerLevel server)
                || !WaterRenewal.enabled()) return allowed;
        return WaterRenewal.allowed(server, destination);
    }
}
