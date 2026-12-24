package com.bettercontent.bettercompatfixes.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

@Mixin(value = Collider.class, remap = false)
public interface PreviewColliderAccess {
    @Invoker("applyReach") void betterContent$applyReach(LivingEntityPatch<?> patch, Joint joint, OpenMatrix4f pose);
    @Invoker("transform") void betterContent$transformCopy(OpenMatrix4f transform);
}
