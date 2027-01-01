package com.goodcontent.crossmodfixes.nativefixture;

import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge's anonymous mock claims to own local input even on dedicated servers.
 * ParCool constructs client-only key handlers in the player constructor as a result.
 * This userdev-only fixture changes neither real players nor the two tests' assertions. */
@Mixin(targets = "net.minecraft.gametest.framework.GameTestHelper$2", remap = false)
abstract class DedicatedMockPlayerMixin {
    @Inject(method = "isLocalPlayer", at = @At("HEAD"), cancellable = true, require = 1)
    private void gc$noLocalKeyboard(CallbackInfoReturnable<Boolean> ci) {
        if (ModList.get().isLoaded("parcool")) ci.setReturnValue(false);
    }
}
