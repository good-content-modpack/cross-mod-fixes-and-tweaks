package com.goodcontent.crossmodfixes.compat;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Immutable after promotion. No lookup ever loads a chunk or recomputes a watershed. */
public final class WaterRenewal {
    private static final TagKey<Fluid> FINITE = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("good_content", "finite_extraction"));

    public interface Carrier {
        WaterRenewalMask goodcontent$renewal();
        void goodcontent$renewal(WaterRenewalMask mask);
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
        var mask = carrier(chunk).goodcontent$renewal();
        return mask != null && mask.contains(pos.getX(), pos.getY(), pos.getZ());
    }

    public static void capture(ChunkAccess chunk, BitSet candidates) {
        carrier(chunk).goodcontent$renewal(WaterRenewalMask.captured(chunk.getMinBuildHeight(), candidates));
    }

    // Only the proto -> full constructor calls this. Disk loads of already playable
    // chunks must never treat player-placed water as new natural water.
    public static void promote(ServerLevel level, ProtoChunk source, LevelChunk chunk) {
        if (level.dimension() != Level.OVERWORLD || !enabled()) return;
        int min = chunk.getMinBuildHeight(), sea = level.getSeaLevel() - 1;
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        var candidates = carrier(source).goodcontent$renewal();
        BitSet bits = new BitSet();
        // Exclude falling water, dry channels, structures and blocked portions of the plan.
        if (candidates != null) {
            for (int i = candidates.nextBit(0); i >= 0; i = candidates.nextBit(i + 1)) {
                int y = candidates.worldY(i);
                if (chunk.isOutsideBuildHeight(y)) continue;
                at.set(baseX + (i & 15), y, baseZ + ((i >>> 4) & 15));
                if (naturalSource(chunk, at)) bits.set(WaterRenewalMask.index(at.getX(), y - min, at.getZ()));
            }
        }
        // Only the continuous sea column, never a cave below its floor. Use the
        // actual ocean tag, not DW's wider exclusion list for river generation.
        for (int x = baseX; x < baseX + 16; x++) {
            for (int z = baseZ; z < baseZ + 16; z++) {
                if (!chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z))
                        .is(BiomeTags.IS_OCEAN)) continue;
                for (int y = sea; y >= min && naturalSource(chunk, at.set(x, y, z)); y--) {
                    bits.set(WaterRenewalMask.index(x, y - min, z));
                }
            }
        }
        capture(chunk, bits);
    }

    private static boolean naturalSource(LevelChunk chunk, BlockPos pos) {
        BlockState state = chunk.getBlockState(pos);
        return naturalSource(state, state.getFluidState());
    }

    static boolean naturalSource(BlockState state, FluidState fluid) {
        if (state.is(Blocks.ICE)) return true;
        if (!fluid.is(Fluids.WATER) || !fluid.isSource()) return false;
        // Only open water or the known natural aquatic cover continues a water column.
        // A waterlogged solid can conceal an entirely different space below it.
        return state.is(Blocks.WATER) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.BUBBLE_COLUMN);
    }

    public static void save(ChunkAccess chunk, CompoundTag tag) {
        var mask = carrier(chunk).goodcontent$renewal();
        if (mask != null) mask.write(tag);
    }

    public static void load(ChunkAccess chunk, CompoundTag tag) {
        carrier(chunk).goodcontent$renewal(WaterRenewalMask.read(tag));
    }
}
