package com.goodcontent.crossmodfixes.mixin.pneumaticcraft.tconhead;

import com.goodcontent.crossmodfixes.compat.pneumaticcraft.StoredJackhammerHead;
import com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy;
import me.desht.pneumaticcraft.common.item.JackHammerItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.desht.pneumaticcraft.common.item.JackHammerItem$DrillBitHandler", remap = false)
abstract class JackHammerDrillBitHeadMixin implements StoredJackhammerHead.Handler {
    @Shadow @Final private ItemStack jackhammerStack;
    @Unique private boolean betterContent$unreadableHead;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void betterContent$loadTconHead(final ItemStack stack, final CallbackInfo ci) {
        if (!((Object) this instanceof JackHammerItem.DrillBitHandler handler)) return;
        if (!StoredJackhammerHead.present(stack)) return;

        final ItemStack head = StoredJackhammerHead.canResolve()
                ? TconJackhammerHeadPolicy.readInstalledHead(stack) : ItemStack.EMPTY;
        betterContent$unreadableHead = head.isEmpty();
        // Override the synthesized native bit even when the TCon payload cannot be decoded.
        handler.setStackInSlot(0, head);
    }

    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true, remap = false)
    private void betterContent$validateTconHead(final int slot, final ItemStack candidate,
                                                final CallbackInfoReturnable<Boolean> cir) {
        if (betterContent$unreadableHead && !candidate.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        if (StoredJackhammerHead.canResolve() && TconJackhammerHeadPolicy.isPickHeadIdentity(candidate)) {
            cir.setReturnValue(TconJackhammerHeadPolicy.isSupportedHead(candidate));
        }
    }

    @Inject(method = "save", at = @At("RETURN"), remap = false)
    private void betterContent$persistTconHead(final CallbackInfo ci) {
        if (!((Object) this instanceof JackHammerItem.DrillBitHandler handler)) return;
        if (betterContent$unreadableHead) {
            StoredJackhammerHead.suppressLegacyBit(jackhammerStack.getOrCreateTag());
            return;
        }
        if (StoredJackhammerHead.canResolve()) {
            TconJackhammerHeadPolicy.writeInstalledHead(jackhammerStack, handler.getStackInSlot(0));
        }
    }

    @Override
    public boolean crossModFixes$storedHeadUnavailable() { return betterContent$unreadableHead; }
}
