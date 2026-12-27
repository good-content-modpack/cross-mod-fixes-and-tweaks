package com.goodcontent.crossmodfixes.mixin.pneumaticcraft.tconhead;

import com.goodcontent.crossmodfixes.compat.pneumaticcraft.StoredJackhammerHead;
import com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.desht.pneumaticcraft.common.inventory.JackhammerSetupMenu$SlotDrillBit", remap = false)
abstract class JackhammerSetupSlotHeadMixin extends SlotItemHandler {
    protected JackhammerSetupSlotHeadMixin(IItemHandler handler, int index, int x, int y) { super(handler, index, x, y); }

    @Inject(method = {"mayPlace(Lnet/minecraft/world/item/ItemStack;)Z", "m_5857_(Lnet/minecraft/world/item/ItemStack;)Z"},
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1, remap = false)
    private void betterContent$allowAuthenticPickHead(final ItemStack candidate,
                                                       final CallbackInfoReturnable<Boolean> cir) {
        if (getItemHandler() instanceof StoredJackhammerHead.Handler handler && handler.crossModFixes$storedHeadUnavailable()) {
            cir.setReturnValue(false);
            return;
        }
        if (StoredJackhammerHead.canResolve() && TconJackhammerHeadPolicy.isPickHeadIdentity(candidate)) {
            cir.setReturnValue(TconJackhammerHeadPolicy.isSupportedHead(candidate));
        }
    }
}
