package com.goodcontent.crossmodfixes.compat.pneumaticcraft;

import me.desht.pneumaticcraft.common.item.JackHammerItem;
import net.minecraft.world.item.ItemStack;

/** Persists wear on the physical pick head after each successful player block break. */
public final class TconJackhammerHeadWear {
    private TconJackhammerHeadWear() {
    }

    public static void afterSuccessfulHarvest(final ItemStack held) {
        if (!(held.getItem() instanceof JackHammerItem)) return;

        final JackHammerItem.DrillBitHandler handler = JackHammerItem.getDrillBitHandler(held);
        if (handler == null) return;
        final ItemStack head = handler.getStackInSlot(0);
        if (!TconJackhammerHeadPolicy.isSupportedHead(head)) return;
        TconJackhammerHeadPolicy.applySuccessfulBreakWear(head);
        handler.save();
    }
}
