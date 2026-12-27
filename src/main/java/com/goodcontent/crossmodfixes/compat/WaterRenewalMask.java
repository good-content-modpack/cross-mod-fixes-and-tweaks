package com.goodcontent.crossmodfixes.compat;

import java.util.BitSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Immutable water evidence with the absolute origin of its vertical bit index. */
public final class WaterRenewalMask {
    static final String V1 = "cross_mod_fixes:renewable_water_v1";
    static final String V2 = "cross_mod_fixes:renewable_water_v2";
    private static final int MAX_LAYERS = 4096;
    private static final int MAX_WORDS = MAX_LAYERS * 4;
    private final Integer minY;
    private final BitSet bits;
    private final long[] unlocated;

    private WaterRenewalMask(Integer minY, BitSet bits, long[] unlocated) {
        this.minY = minY;
        this.bits = bits;
        this.unlocated = unlocated;
    }

    static WaterRenewalMask captured(int minY, BitSet candidates) {
        if (candidates.isEmpty() || candidates.length() > (MAX_LAYERS << 8) || !originInRange(minY)) return null;
        return new WaterRenewalMask(minY, (BitSet) candidates.clone(), null);
    }

    boolean contains(int x, int worldY, int z) {
        if (minY == null) return false;
        long y = (long) worldY - minY;
        return y >= 0 && y < MAX_LAYERS && bits.get(index(x, (int) y, z));
    }

    static int index(int x, int relativeY, int z) {
        return (relativeY << 8) | ((z & 15) << 4) | (x & 15);
    }

    int nextBit(int index) { return bits.nextSetBit(index); }

    int worldY(int bit) { return minY + (bit >>> 8); }

    void write(CompoundTag chunk) {
        CompoundTag data = new CompoundTag();
        if (minY == null) data.putBoolean("origin_unknown", true);
        else data.putInt("min_y", minY);
        data.putLongArray("bits", minY == null ? unlocated.clone() : bits.toLongArray());
        chunk.put(V2, data);
    }

    static WaterRenewalMask read(CompoundTag chunk) {
        if (chunk.contains(V2)) {
            if (!chunk.contains(V2, Tag.TAG_COMPOUND)) return null;
            CompoundTag data = chunk.getCompound(V2);
            if (!data.contains("bits", Tag.TAG_LONG_ARRAY)) return null;
            long[] words = data.getLongArray("bits");
            if (data.getBoolean("origin_unknown")) return fromWords(null, words);
            if (!data.contains("min_y", Tag.TAG_INT)) return null;
            return fromWords(data.getInt("min_y"), words);
        }
        if (!chunk.contains(V1, Tag.TAG_LONG_ARRAY)) return null;
        long[] words = chunk.getLongArray(V1);
        // In 1.20.1 ChunkSerializer writes yPos from this chunk's minimum section,
        // alongside the old mask. Never guess the origin from the loaded dimension.
        if (!chunk.contains("yPos", Tag.TAG_INT)) return fromWords(null, words);
        long legacyMin = (long) chunk.getInt("yPos") * 16;
        return fromWords(originInRange(legacyMin) ? (int) legacyMin : null, words);
    }

    private static boolean originInRange(long min) {
        return min >= Integer.MIN_VALUE && min <= Integer.MAX_VALUE - MAX_LAYERS;
    }

    private static WaterRenewalMask fromWords(Integer minY, long[] words) {
        if (words.length == 0 || words.length > MAX_WORDS || (minY != null && !originInRange(minY))) return null;
        if (minY == null) return new WaterRenewalMask(null, new BitSet(), words.clone());
        return new WaterRenewalMask(minY, BitSet.valueOf(words), null);
    }
}
