package com.goodcontent.crossmodfixes.mixin.minecraft;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractFurnaceMenu.class)
public abstract class FurnacePlankFuelMixin {
    @Shadow protected abstract boolean canSmelt(ItemStack stack);
    @Shadow protected abstract boolean isFuel(ItemStack stack);

    // Decline the input branch only when vanilla's following fuel branch can move items.
    // Leave transfer, partial stacks, callbacks and manual input to the original menu.
    @Redirect(method = "quickMoveStack", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractFurnaceMenu;canSmelt(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean goodcontent$preferPlankFuel(AbstractFurnaceMenu menu, ItemStack stack) {
        if (menu.getClass() == FurnaceMenu.class && stack.is(ItemTags.PLANKS) && isFuel(stack)) {
            var fuel = menu.getSlot(1);
            var existing = fuel.getItem();
            if (fuel.mayPlace(stack) && (existing.isEmpty() || (ItemStack.isSameItemSameTags(existing, stack)
                    && existing.getCount() < fuel.getMaxStackSize(stack)))) return false;
        }
        return canSmelt(stack);
    }
}
