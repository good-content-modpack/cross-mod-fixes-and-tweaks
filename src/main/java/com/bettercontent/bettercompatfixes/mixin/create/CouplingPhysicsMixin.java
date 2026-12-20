package com.bettercontent.bettercompatfixes.mixin.create;

import com.simibubi.create.content.contraptions.minecart.CouplingPhysics;
import com.simibubi.create.content.contraptions.minecart.capability.MinecartController;
import net.createmod.catnip.data.Couple;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Don't let a parked coupling keep its own chunks accessible after the last ticket leaves. */
@Mixin(value = CouplingPhysics.class, remap = false)
abstract class CouplingPhysicsMixin {
    @Inject(method = "tickCoupling", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void better_compat_fixes$skipInactivePair(Level level, Couple<MinecartController> pair,
                                                            CallbackInfo ci) {
        if (!(level instanceof ServerLevel server)) return;
        // Create's level tick can still see both controllers after entity ticking stops.
        // Its collision lookup requests FULL again. Check simulation without reading blocks;
        // keep native physics across a boundary if either end is still ticking.
        var first = pair.getFirst().cart();
        var second = pair.getSecond().cart();
        if (first != null && second != null && !server.isPositionEntityTicking(first.blockPosition())
                && !server.isPositionEntityTicking(second.blockPosition())) ci.cancel();
    }
}
