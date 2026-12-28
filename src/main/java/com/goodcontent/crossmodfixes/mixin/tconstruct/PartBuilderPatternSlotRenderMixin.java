package com.goodcontent.crossmodfixes.mixin.tconstruct;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Unique;

/** Hides the obsolete physical pattern slot unless legacy saved content still needs retrieval. */
@Mixin(AbstractContainerScreen.class)
public abstract class PartBuilderPatternSlotRenderMixin {
    private static final String PATTERN_SLOT =
        "slimeknights.tconstruct.tables.menu.PartBuilderContainerMenu$PatternSlot";

    @Inject(
        method = {
            "renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V",
            "m_280092_(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V"
        },
        at = @At("HEAD"),
        cancellable = true,
        require = 1,
        remap = false
    )
    private void cross_mod_fixes$hidePatternSlot(GuiGraphics graphics, Slot slot, CallbackInfo callback) {
        if (gc$hideEmptyPatternSlot(slot)) callback.cancel();
    }

    @Inject(method = {"isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", "m_97774_(Lnet/minecraft/world/inventory/Slot;DD)Z"},
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void gc$ignoreEmptyPatternSlotHover(Slot slot, double mouseX, double mouseY, CallbackInfoReturnable<Boolean> ci) {
        if (gc$hideEmptyPatternSlot(slot)) ci.setReturnValue(false);
    }

    @Unique private static boolean gc$hideEmptyPatternSlot(Slot slot) {
        return slot.getClass().getName().equals(PATTERN_SLOT) && !slot.hasItem();
    }
}
