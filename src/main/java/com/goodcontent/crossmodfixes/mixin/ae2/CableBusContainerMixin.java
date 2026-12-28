package com.goodcontent.crossmodfixes.mixin.ae2;

import appeng.parts.CableBusContainer;
import com.goodcontent.crossmodfixes.compat.ae2.SourcePorts;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CableBusContainer.class, remap = false)
abstract class CableBusContainerMixin {
    @Inject(method = "removePartWithoutUpdates(Lnet/minecraft/core/Direction;)V", at = @At(value = "INVOKE",
        target = "Lappeng/parts/CableBusStorage;removePart(Lnet/minecraft/core/Direction;)V"), require = 1, allow = 1)
    private void gc$retireSideCredit(Direction side, CallbackInfo ci) {
        // This is the side-slot erase shared by removal and replacement, *not* removeFromWorld().
        SourcePorts.retireSideCredit(((CableBusContainer) (Object) this).getBlockEntity(), side);
    }
}
