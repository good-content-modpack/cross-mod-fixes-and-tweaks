package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.WaterRenewal;
import com.goodcontent.crossmodfixes.compat.WaterRenewalMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
public abstract class WaterMaskMixin implements WaterRenewal.Carrier {
    @Unique private volatile WaterRenewalMask goodcontent$waterMask;
    @Override public WaterRenewalMask goodcontent$renewal() { return goodcontent$waterMask; }
    @Override public void goodcontent$renewal(WaterRenewalMask mask) { goodcontent$waterMask = mask; }
}
