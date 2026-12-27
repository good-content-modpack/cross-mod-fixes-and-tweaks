package com.goodcontent.crossmodfixes.compat.pneumaticcraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Storage marker readable with PneumaticCraft installed, even without TConstruct. */
public final class StoredJackhammerHead {
    public static final String TAG = "BetterContentTconPickHead";

    private StoredJackhammerHead() {}

    public interface Handler {
        boolean crossModFixes$storedHeadUnavailable();
    }

    public static boolean present(ItemStack stack) { return present(stack.getTag()); }

    static boolean present(CompoundTag tag) { return tag != null && tag.contains(TAG); }

    public static boolean canResolve() { return ModList.get().isLoaded("tconstruct"); }

    public static void suppressLegacyBit(CompoundTag root) {
        if (present(root)) root.putString("DrillBit", "NONE");
    }
}
