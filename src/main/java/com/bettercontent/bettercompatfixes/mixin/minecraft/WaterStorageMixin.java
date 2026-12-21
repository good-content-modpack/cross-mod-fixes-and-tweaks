package com.bettercontent.bettercompatfixes.mixin.minecraft;

import com.bettercontent.bettercompatfixes.compat.WaterRenewal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// C2ME's async save path can bypass Forge's ChunkMap Save event. Attach to
// the actual chunk payload, including intermediate proto chunks on shutdown.
@Mixin(value = ChunkSerializer.class, remap = false)
public abstract class WaterStorageMixin {
    @Inject(method = {"write", "m_63454_"}, at = @At("RETURN"), require = 1)
    private static void bettercontent$saveWater(ServerLevel level, ChunkAccess chunk,
            CallbackInfoReturnable<CompoundTag> cir) {
        WaterRenewal.save(chunk, cir.getReturnValue());
    }

    @Inject(method = {"read", "m_188230_"}, at = @At("RETURN"), require = 1)
    private static void bettercontent$loadWater(ServerLevel level, PoiManager poi, ChunkPos pos, CompoundTag tag,
            CallbackInfoReturnable<ProtoChunk> cir) {
        WaterRenewal.load(cir.getReturnValue(), tag);
    }
}
