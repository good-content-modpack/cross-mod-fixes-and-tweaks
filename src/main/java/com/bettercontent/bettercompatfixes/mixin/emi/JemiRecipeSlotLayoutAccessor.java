package com.bettercontent.bettercompatfixes.mixin.emi;

import java.util.List;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The layout exposes its slots publicly, but not the widgets attached to them. */
@Mixin(value = RecipeLayout.class, remap = false)
public interface JemiRecipeSlotLayoutAccessor {
    @Accessor("allWidgets")
    List<IRecipeWidget> betterCompat$getWidgets();
}
