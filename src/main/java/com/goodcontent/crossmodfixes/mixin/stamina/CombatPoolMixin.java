package com.goodcontent.crossmodfixes.mixin.stamina;

import com.goodcontent.crossmodfixes.compat.stamina.SharedStamina;
import com.goodcontent.crossmodfixes.compat.stamina.StaminaUnits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

@Mixin(value = PlayerPatch.class, remap = false)
abstract class CombatPoolMixin {
    @Inject(method = "getStamina", at = @At("HEAD"), cancellable = true, require = 1)
    private void gc$balance(CallbackInfoReturnable<Float> ci) {
        var patch = (PlayerPatch<?>) (Object) this;
        var pool = SharedStamina.pool(patch.getOriginal());
        if (pool != null) ci.setReturnValue(StaminaUnits.combat(pool.value(), pool.max(), patch.getMaxStamina()));
    }

    @Inject(method = "hasStamina", at = @At("HEAD"), cancellable = true, require = 1)
    private void gc$exhaustion(float cost, CallbackInfoReturnable<Boolean> ci) {
        var pool = SharedStamina.pool(((PlayerPatch<?>) (Object) this).getOriginal());
        if (pool != null && cost > 0 && pool.isExhausted()) ci.setReturnValue(false);
    }

    @Inject(method = "setStamina", at = @At("HEAD"), cancellable = true, require = 1)
    private void gc$change(float requested, CallbackInfo ci) {
        var patch = (PlayerPatch<?>) (Object) this;
        var pool = SharedStamina.pool(patch.getOriginal());
        if (pool == null) return;
        ci.cancel();
        double delta = StaminaUnits.delta(pool.value(), pool.max(), patch.getMaxStamina(), requested);
        if (delta < 0) pool.consume(-delta);
        if (delta > 0) pool.recover(delta);
    }

    // Only these two calls are passive regeneration / max clamping. Leave the rest
    // of Epic Fight's action timers and explicit restores (including Diet) alone.
    @Redirect(method = "serverTick", require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;setStamina(F)V"))
    private void gc$oneClock(PlayerPatch<?> patch, float amount) {
        if (SharedStamina.pool(patch.getOriginal()) == null) patch.setStamina(amount);
    }
}
