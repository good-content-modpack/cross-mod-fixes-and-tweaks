package com.bettercontent.bettercompatfixes.mixin.emi;

import com.bettercontent.bettercompatfixes.compat.emi.RichSlotTooltip;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.TagEmiIngredient;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import mezz.jei.api.gui.ingredient.IRecipeSlotRichTooltipCallback;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Adapts EMI 1.1.24 recipe slots to the pinned JEI 15.75 API. */
@Mixin(value = JemiRecipeSlot.class, remap = false)
public abstract class JemiRecipeSlotViewMixin implements IRecipeSlotView {
    @Shadow(remap = false) @Final public EmiIngredient stack;

    @ModifyExpressionValue(method = "<init>", require = 1, allow = 1, at = @At(value = "FIELD",
            target = "Ldev/emi/emi/jemi/impl/JemiRecipeSlotBuilder;richTooltipCallback:Lmezz/jei/api/gui/ingredient/IRecipeSlotRichTooltipCallback;"))
    private static IRecipeSlotRichTooltipCallback betterCompat$richTooltip(IRecipeSlotRichTooltipCallback callback) {
        return RichSlotTooltip.adapt(callback);
    }

    @Override
    public List<ITypedIngredient<?>> getAllIngredientsList() {
        return getAllIngredients().toList();
    }

    @Override
    public Stream<ITypedIngredient<?>> getDisplayedIngredients() {
        // A plain JEMI slot has no display override; EMI uses its alternatives for display.
        return getAllIngredients();
    }

    @Override
    public Optional<TagKey<?>> getTagKey() {
        return stack instanceof TagEmiIngredient tag ? Optional.of(tag.key) : Optional.empty();
    }
}
