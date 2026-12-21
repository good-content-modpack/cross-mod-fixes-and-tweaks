package com.bettercontent.bettercompatfixes.mixin.dynamicwaters;

import com.AdamNew.dynamicwaters.HydrologyManager.RiverCarving;
import com.bettercontent.bettercompatfixes.compat.RiverBoundaries;
import java.util.BitSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.AdamNew.dynamicwaters.HydrologyManager", remap = false)
public abstract class RiverGenerationMixin {
    @Shadow @Final private static ConcurrentHashMap<Long, RiverCarving[]> SURFACE_CARVINGS;

    // DW 14.1.0 calls lowerPonds immediately after rememberSurfaceCarvings.
    // Peek only: the later repair pass still owns and consumes this entry.
    @Inject(method = "lowerPonds", at = @At("HEAD"), require = 1)
    private static void bettercontent$captureRiver(ChunkAccess chunk, int x, int z, int[] surface,
            BitSet[] protectedBlocks, int minY, ChunkGenerator generator, RandomState random, CallbackInfo ci) {
        RiverCarving[] cuts = SURFACE_CARVINGS.get(chunk.getPos().toLong());
        if (cuts != null) RiverBoundaries.capture(chunk, cuts, surface, generator, random);
    }
}
