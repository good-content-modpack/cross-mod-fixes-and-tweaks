package com.goodcontent.crossmodfixes.mixin.stamina;

import com.alrex.parcool.api.stamina.IReadableStamina;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.stamina.ReadonlyStamina;
import com.alrex.parcool.common.stamina.impl.ParCoolStamina;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ParCool accepts client balance packets only into a ReadonlyStamina field. Replace that
 * slot, not the action processor: native working ticks already debit mutable pools. */
@Mixin(value = Parkourability.class, remap = false)
abstract class ServerPoolMixin {
    @Shadow @Final private Player player;
    @Shadow private IReadableStamina stamina;

    @Inject(method = "getStamina", at = @At("HEAD"), require = 1)
    private void gc$serverPool(CallbackInfoReturnable<IReadableStamina> ci) {
        if (player instanceof ServerPlayer && player.isAddedToWorld() && stamina instanceof ReadonlyStamina)
            stamina = new ParCoolStamina(player, null);
    }
}
