package com.goodcontent.crossmodfixes.mixin.arsnouveau;

import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLight;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EffectLight.class, remap = false)
public abstract class EffectLightMixin {
    // Filter the grant itself: keep Glowing and never strip Night Vision from other sources.
    @WrapWithCondition(
            method = "onResolveEntity",
            at = @At(value = "INVOKE", target = "Lcom/hollingsworth/arsnouveau/common/spell/effect/EffectLight;"
                    + "applyConfigPotion(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffect;"
                    + "Lcom/hollingsworth/arsnouveau/api/spell/SpellStats;)V"),
            require = 2
    )
    private boolean goodContent$allowLightEffect(EffectLight light, LivingEntity target, MobEffect effect, SpellStats stats) {
        return effect != MobEffects.NIGHT_VISION;
    }
}
