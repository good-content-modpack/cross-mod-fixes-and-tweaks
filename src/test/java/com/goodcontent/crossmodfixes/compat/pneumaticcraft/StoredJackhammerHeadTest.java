package com.goodcontent.crossmodfixes.compat.pneumaticcraft;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class StoredJackhammerHeadTest {
    @Test void legacyMirroredBitIsSuppressedWithoutDecodingOrRemovingHead() {
        CompoundTag root = new CompoundTag();
        root.putString("DrillBit", "DIAMOND");
        StoredJackhammerHead.suppressLegacyBit(root);
        assertFalse(StoredJackhammerHead.present(root));
        assertEquals("DIAMOND", root.getString("DrillBit"));
        CompoundTag unresolved = new CompoundTag();
        unresolved.putString("id", "tconstruct:pick_head");
        unresolved.putInt("wear", 42);
        root.put(StoredJackhammerHead.TAG, unresolved);
        assertTrue(StoredJackhammerHead.present(root));
        StoredJackhammerHead.suppressLegacyBit(root);
        assertEquals("NONE", root.getString("DrillBit"));
        assertSame(unresolved, root.getCompound(StoredJackhammerHead.TAG));
        assertEquals(42, root.getCompound(StoredJackhammerHead.TAG).getInt("wear"));
    }
}
