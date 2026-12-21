package com.bettercontent.bettercompatfixes.mixin.minecraft;

import com.bettercontent.bettercompatfixes.compat.WaterRenewal;
import java.util.BitSet;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
public abstract class WaterMaskMixin implements WaterRenewal.Carrier {
    @Unique private volatile BitSet bettercontent$waterMask;
    @Override public BitSet bettercontent$renewal() { return bettercontent$waterMask; }
    @Override public void bettercontent$renewal(BitSet bits) { bettercontent$waterMask = bits; }
}
