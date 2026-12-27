package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.mixin.minecraft.WaterMaskMixin;
import java.util.BitSet;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WaterRenewalMaskTest {
    @Test void v2CoordinatesDoNotFollowANewSavedChunkMinimumAndCaptureOwnsItsBits() {
        var candidates = atRelativeY(4);
        var original = WaterRenewalMask.captured(-64, candidates);
        candidates.clear();
        assertTrue(original.contains(3, -60, 7));
        var saved = new CompoundTag();
        original.write(saved);
        saved.putInt("yPos", -8);
        var reloaded = WaterRenewalMask.read(saved);
        assertTrue(reloaded.contains(3, -60, 7));
        assertFalse(reloaded.contains(3, -124, 7));
        assertFalse(reloaded.contains(3, -65, 7));
        assertFalse(reloaded.contains(4, -60, 7));
        assertTrue(WaterRenewal.Carrier.class.isAssignableFrom(WaterMaskMixin.class));
    }

    @Test void legacyUsesOnlyItsSavedMinimumSection() {
        var saved = new CompoundTag();
        saved.putLongArray(WaterRenewalMask.V1, atRelativeY(4).toLongArray());
        saved.putInt("yPos", -4);
        var located = WaterRenewalMask.read(saved);
        assertTrue(located.contains(3, -60, 7));
        var rewritten = new CompoundTag();
        rewritten.putInt("yPos", -8);
        located.write(rewritten);
        assertTrue(WaterRenewalMask.read(rewritten).contains(3, -60, 7));
        assertFalse(WaterRenewalMask.read(rewritten).contains(3, -124, 7));
    }

    @Test void unknownLegacyOriginStaysInactiveEvenAfterResaveAndRetainsBytes() {
        long[] words = atRelativeY(4).toLongArray();
        var saved = new CompoundTag();
        saved.putLongArray(WaterRenewalMask.V1, words);
        saved.putString("yPos", "-4");
        var unknown = WaterRenewalMask.read(saved);
        assertFalse(unknown.contains(3, -60, 7));
        assertEquals(-1, unknown.nextBit(0));
        var rewritten = new CompoundTag();
        unknown.write(rewritten);
        rewritten.putInt("yPos", -4);
        assertArrayEquals(words, rewritten.getCompound(WaterRenewalMask.V2).getLongArray("bits"));
        assertFalse(WaterRenewalMask.read(rewritten).contains(3, -60, 7));
    }

    @Test void malformedV2DoesNotAdoptLegacyBitsAndOverBudgetDataIsRejected() {
        var saved = new CompoundTag();
        saved.putLongArray(WaterRenewalMask.V1, atRelativeY(4).toLongArray());
        saved.putInt("yPos", -4);
        assertTrue(WaterRenewalMask.read(saved).contains(3, -60, 7));
        var invalid = new CompoundTag();
        invalid.putLongArray("bits", new long[16_385]);
        invalid.putInt("min_y", -64);
        saved.put(WaterRenewalMask.V2, invalid);
        assertNull(WaterRenewalMask.read(saved));
    }

    private static BitSet atRelativeY(int relativeY) {
        var bits = new BitSet();
        bits.set(WaterRenewalMask.index(3, relativeY, 7));
        return bits;
    }
}
