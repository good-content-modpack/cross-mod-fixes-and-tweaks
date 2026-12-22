package com.bettercontent.bettercompatfixes.mixin.emi;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.emi.jemi.impl.JemiIngredientAcceptor;
import mezz.jei.api.ingredients.IIngredientType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = JemiIngredientAcceptor.class, remap = false)
public abstract class JemiRecipeSlotIngredientsMixin {
    // JEI lists allow null placeholders (e.g. an entity without a spawn egg). JEMI indexes
    // only nonempty alternatives and does not use focus links. Leave JEI's linked list intact.
    @WrapOperation(method = "addIngredients(Lmezz/jei/api/ingredients/IIngredientType;Ljava/util/List;)Ldev/emi/emi/jemi/impl/JemiIngredientAcceptor;",
            require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Ldev/emi/emi/jemi/impl/JemiIngredientAcceptor;addIngredient(Lmezz/jei/api/ingredients/IIngredientType;Ljava/lang/Object;)Ldev/emi/emi/jemi/impl/JemiIngredientAcceptor;"))
    private JemiIngredientAcceptor betterCompat$skipEmptyAlternative(JemiIngredientAcceptor acceptor,
            IIngredientType<?> type, Object ingredient, Operation<JemiIngredientAcceptor> original) {
        return ingredient == null ? acceptor : original.call(acceptor, type, ingredient);
    }
}
