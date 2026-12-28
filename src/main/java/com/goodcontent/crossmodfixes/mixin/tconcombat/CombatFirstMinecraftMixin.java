package com.goodcontent.crossmodfixes.mixin.tconcombat;

import com.goodcontent.crossmodfixes.client.CombatMiningRouting;
import com.goodcontent.crossmodfixes.client.CombatMiningPolicy.Route;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Run before EF's own HEAD cancellation so tool swaps still clear native mining progress. */
@Mixin(value = Minecraft.class, priority = 1100)
public abstract class CombatFirstMinecraftMixin {
    @Shadow(aliases = "f_91078_", remap = false) private int missTime;

    @Inject(method = {"startAttack()Z", "m_202354_()Z"}, at = @At("HEAD"),
            cancellable = true, remap = false, require = 1)
    private void betterContentFixes$neverStartBlockAttack(CallbackInfoReturnable<Boolean> cir) {
        var minecraft = (Minecraft) (Object) this;
        if (minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.BLOCK
                && CombatMiningRouting.current() == Route.COMBAT) {
            if (minecraft.gameMode != null) minecraft.gameMode.stopDestroyBlock();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"continueAttack(Z)V", "m_91386_(Z)V"}, at = @At("HEAD"),
            cancellable = true, remap = false, require = 1)
    private void betterContentFixes$neverContinueBlockAttack(boolean held, CallbackInfo ci) {
        var minecraft = (Minecraft) (Object) this;
        if (CombatMiningRouting.current() == Route.COMBAT) {
            if (!held) missTime = 0; // Retain the vanilla release reset before suppressing mining.
            // Do not touch key mappings: EF must still see normal attack/innate input.
            if (minecraft.gameMode != null) minecraft.gameMode.stopDestroyBlock();
            ci.cancel();
        }
    }
}
