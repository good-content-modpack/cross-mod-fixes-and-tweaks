package com.bettercontent.bettercompatfixes.compat;

import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Immutable after promotion. No lookup ever loads a chunk or recomputes a watershed. */
public final class WaterRenewal {
    private static final String KEY = "better_compat_fixes:renewable_water_v1";
    private static final TagKey<Fluid> FINITE = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("better_content", "finite_extraction"));

    public interface Carrier {
        BitSet bettercontent$renewal();
        void bettercontent$renewal(BitSet bits);
    }

    private WaterRenewal() {}

    public static boolean enabled() { return Fluids.WATER.is(FINITE); }

    private static Carrier carrier(ChunkAccess chunk) {
        return (Carrier) (chunk instanceof ImposterProtoChunk wrapper ? wrapper.getWrapped() : chunk);
    }

    public static boolean allowed(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD || level.isOutsideBuildHeight(pos)) return false;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        BitSet bits = carrier(chunk).bettercontent$renewal();
        return bits != null && bits.get(index(pos.getX(), pos.getY() - chunk.getMinBuildHeight(), pos.getZ()));
    }

    static int index(int x, int relativeY, int z) {
        return (relativeY << 8) | ((z & 15) << 4) | (x & 15);
    }

    public static void capture(ChunkAccess chunk, BitSet candidates) {
        carrier(chunk).bettercontent$renewal(candidates.isEmpty() ? null : candidates);
    }

    // Only the proto -> full constructor calls this. Disk loads of already playable
    // chunks must never treat player-placed water as new natural water.
    public static void promote(ServerLevel level, ProtoChunk source, LevelChunk chunk) {
        if (level.dimension() != Level.OVERWORLD || !enabled()) return;
        int min = chunk.getMinBuildHeight(), sea = level.getSeaLevel() - 1;
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BitSet candidates = carrier(source).bettercontent$renewal();
        BitSet bits = new BitSet();
        // Exclude falling water, dry channels, structures and blocked portions of the plan.
        if (candidates != null) {
            for (int i = candidates.nextSetBit(0); i >= 0; i = candidates.nextSetBit(i + 1)) {
                at.set(baseX + (i & 15), min + (i >>> 8), baseZ + ((i >>> 4) & 15));
                if (naturalSource(chunk, at)) bits.set(i);
            }
        }
        // Only the continuous sea column, never a cave below its floor. Use the
        // actual ocean tag, not DW's wider exclusion list for river generation.
        for (int x = baseX; x < baseX + 16; x++) {
            for (int z = baseZ; z < baseZ + 16; z++) {
                if (!chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z))
                        .is(BiomeTags.IS_OCEAN)) continue;
                for (int y = sea; y >= min && naturalSource(chunk, at.set(x, y, z)); y--) {
                    bits.set(index(x, y - min, z));
                }
            }
        }
        capture(chunk, bits);
    }

    private static boolean naturalSource(LevelChunk chunk, BlockPos pos) {
        return chunk.getFluidState(pos).is(Fluids.WATER) || chunk.getBlockState(pos).is(Blocks.ICE);
    }

    public static void save(ChunkAccess chunk, CompoundTag tag) {
        BitSet bits = carrier(chunk).bettercontent$renewal();
        if (bits != null) tag.putLongArray(KEY, bits.toLongArray());
    }

    public static void load(ChunkAccess chunk, CompoundTag tag) {
        if (!tag.contains(KEY)) return;
        long[] words = tag.getLongArray(KEY);
        if (words.length <= chunk.getHeight() * 4) capture(chunk, BitSet.valueOf(words));
    }
}
