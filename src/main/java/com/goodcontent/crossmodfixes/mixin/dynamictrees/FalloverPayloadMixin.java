package com.goodcontent.crossmodfixes.mixin.dynamictrees;

import com.ferreusveritas.dynamictrees.entity.FallingTreeEntity;
import com.ferreusveritas.dynamictrees.entity.animation.FalloverAnimationHandler;
import com.goodcontent.crossmodfixes.compat.FallenTrunk;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FalloverAnimationHandler.class, remap = false)
abstract class FalloverPayloadMixin {
    @ModifyExpressionValue(method = "dropPayload", at = @At(value = "INVOKE",
            target = "Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity;getPayload()Ljava/util/List;"),
            require = 1, allow = 1)
    private List<ItemStack> crossmod$placeTrunk(List<ItemStack> drops, FallingTreeEntity tree) {
        return FallenTrunk.place(tree, drops);
    }
}
