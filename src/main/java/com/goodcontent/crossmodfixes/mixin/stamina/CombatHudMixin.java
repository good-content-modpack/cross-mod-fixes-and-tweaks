package com.goodcontent.crossmodfixes.mixin.stamina;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.client.gui.BattleModeGui;

@Mixin(value = BattleModeGui.class, remap = false)
abstract class CombatHudMixin {
    @Inject(method = "renderStaminaBar", at = @At("HEAD"), cancellable = true, require = 1)
    private void gc$nativeBar(CallbackInfo ci) { ci.cancel(); }
}
