package com.goodcontent.crossmodfixes.mixin.sleepingoverhaul;

import com.goodcontent.crossmodfixes.compat.sleeping.SleepDangerInterruption;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Mob.class)
abstract class MobTargetMixin {
    @WrapMethod(method = {"setTarget(Lnet/minecraft/world/entity/LivingEntity;)V",
            "m_6710_(Lnet/minecraft/world/entity/LivingEntity;)V"}, remap = false, require = 1, allow = 1)
    private void cross_mod_fixes$afterCommittedTargetChange(LivingEntity proposed, Operation<Void> original) {
        var mob = (Mob) (Object) this;
        var previous = mob.getTarget();
        original.call(proposed);
        if (mob instanceof Enemy && !mob.level().isClientSide()) {
            SleepDangerInterruption.onTargetCommitted(mob, previous);
        }
    }
}
