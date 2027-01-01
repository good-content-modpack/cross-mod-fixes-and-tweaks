package com.goodcontent.crossmodfixes.mixin.stamina;

import com.alrex.parcool.common.stamina.impl.ParCoolStamina;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ParCoolStamina.class, remap = false)
public interface PoolAccess {
    @Accessor("recoverCooldown") int gc$cooldown();
    @Accessor("recoverCooldown") void gc$cooldown(int ticks);
    @Accessor("exhausted") void gc$exhausted(boolean exhausted);
}
