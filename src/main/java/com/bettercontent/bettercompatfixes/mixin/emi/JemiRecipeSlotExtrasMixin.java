package com.bettercontent.bettercompatfixes.mixin.emi;

import com.bettercontent.bettercompatfixes.compat.emi.RecipeSlotExtras;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.jemi.JemiRecipe;
import java.util.Optional;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = JemiRecipe.class, remap = false)
public abstract class JemiRecipeSlotExtrasMixin {
    @WrapOperation(method = "addWidgets", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/recipe/category/IRecipeCategory;createRecipeExtras(Lmezz/jei/api/gui/widgets/IRecipeExtrasBuilder;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;)V"))
    private void betterCompat$slotExtras(IRecipeCategory<?> category, IRecipeExtrasBuilder builder, Object recipe,
            IFocusGroup focuses, Operation<Void> original, @Local(argsOnly = true) WidgetHolder holder,
            @Local Optional<IRecipeLayoutDrawable<?>> layout) {
        if (!category.getRecipeType().getUid().getNamespace().equals("tconstruct")) {
            original.call(category, builder, recipe, focuses);
            return;
        }
        // JEMI's extras builder has null slots and predates JEI's drawable and text widget APIs.
        // Use the same layout JEMI already created for the recipe. No layout means no visible slots.
        if (layout.orElse(null) instanceof RecipeLayout<?> nativeLayout) {
            nativeLayout.ensureRecipeExtrasAreCreated();
            var widgets = ((JemiRecipeSlotLayoutAccessor) nativeLayout).betterCompat$getWidgets();
            RecipeSlotExtras.add(holder, widgets, category.getWidth(), category.getHeight());
        }
    }
}
