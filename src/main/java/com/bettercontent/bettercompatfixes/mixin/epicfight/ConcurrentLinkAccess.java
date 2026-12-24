package com.bettercontent.bettercompatfixes.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import yesman.epicfight.api.animation.types.ConcurrentLinkAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.asset.AssetAccessor;

/** EF exposes the destination, but not the source or phase of its living-motion blend. */
@Mixin(value = ConcurrentLinkAnimation.class, remap = false)
public interface ConcurrentLinkAccess {
    @Accessor("currentAnimation") AssetAccessor<? extends DynamicAnimation> betterContent$source();
    @Accessor("startsAt") float betterContent$startsAt();
}
