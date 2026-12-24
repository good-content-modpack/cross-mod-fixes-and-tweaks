package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.WaterRenewal;
import java.util.BitSet;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
public abstract class WaterMaskMixin implements WaterRenewal.Carrier {
    @Unique private volatile BitSet goodcontent$waterMask;
    @Override public BitSet goodcontent$renewal() { return goodcontent$waterMask; }
    @Override public void goodcontent$renewal(BitSet bits) { goodcontent$waterMask = bits; }
}
