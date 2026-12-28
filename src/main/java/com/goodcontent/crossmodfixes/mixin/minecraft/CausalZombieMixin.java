package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.api.CausalMobSpawns;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;

/** Vanilla reinforcement insertion happens after LivingEntity.hurt has already unwound. */
@Mixin(Zombie.class)
public abstract class CausalZombieMixin {
    @WrapMethod(method = {"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"}, remap = false, require = 1, allow = 1)
    private boolean cross_mod_fixes$reinforcementCause(DamageSource source, float amount, Operation<Boolean> original) {
        return CausalMobSpawns.as((Zombie) (Object) this, () -> original.call(source, amount));
    }
}
