package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.api.CausalMobSpawns;
import com.goodcontent.crossmodfixes.compat.sleeping.SleepDangerInterruption;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;

/** A victim's synchronous death/damage products belong to the victim, never its attacker. */
@Mixin(LivingEntity.class)
public abstract class CausalLivingEntityMixin {
    @WrapMethod(method = {"hurt", "m_6469_"}, remap = false, require = 1)
    private boolean betterContent$damageCause(DamageSource source, float amount, Operation<Boolean> original) {
        Entity victim = (Entity) (Object) this;
        if (victim instanceof ServerPlayer player && player.isSleeping() && ModList.get().isLoaded("sleepingoverhaul")) {
            return CausalMobSpawns.as(victim, () -> SleepDangerInterruption.recordSleepingDamage(player,
                    () -> original.call(source, amount)));
        }
        return CausalMobSpawns.as(victim, () -> original.call(source, amount));
    }

    @WrapMethod(method = {"die", "m_6667_"}, remap = false, require = 1)
    private void betterContent$deathCause(DamageSource source, Operation<Void> original) {
        CausalMobSpawns.runAs((Entity) (Object) this, () -> original.call(source));
    }
}
