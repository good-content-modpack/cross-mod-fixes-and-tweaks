package com.goodcontent.crossmodfixes.mixin.stamina;

import java.util.function.Supplier;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.client.CPSetStamina;

@Mixin(value = CPSetStamina.class, remap = false)
abstract class CombatPacketMixin {
    // Client-authored absolute balances must not overwrite server skill costs or restoration.
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true, require = 1)
    private static void gc$ignoreBalance(CPSetStamina packet, Supplier<NetworkEvent.Context> context, CallbackInfo ci) {
        context.get().setPacketHandled(true);
        ci.cancel();
    }
}
