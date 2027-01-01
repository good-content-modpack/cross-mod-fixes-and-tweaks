package com.goodcontent.crossmodfixes.mixin.epicfight;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.provider.ItemCapabilityProvider;

/** The integration's item-path fallback bypasses Epic Fight's data-driven capabilities.
 * Keep real modifier profiles first, then consult the synchronized pack roster and
 * current reload listener. Never replace the wrapper or mutate a saved tool. */
@Pseudo
@Mixin(targets = "com.minhhjjj.epicfighttinkercompat.tool.capabilities.TCWeaponCapability", remap = false)
abstract class AuthoredMeleeMixin {
    @Unique private static final TagKey<Item> gc$melee = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("cross_mod_fixes", "authored_melee"));
    @Shadow public abstract ToolStack getToolStack();

    @Inject(method = "getWeapon", at = @At("RETURN"), cancellable = true, require = 1)
    private void gc$authoredWeapon(CallbackInfoReturnable<CapabilityItem> ci) {
        if (ci.getReturnValue() != null || getToolStack() == null) return;
        var item = getToolStack().getItem();
        if (!item.builtInRegistryHolder().is(gc$melee)) return;
        var authored = ItemCapabilityProvider.get(item);
        if (authored != null && authored != CapabilityItem.EMPTY && !((Object)this).getClass().isInstance(authored))
            ci.setReturnValue(authored);
    }
}
