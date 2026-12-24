package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class FarmlandTrampleProtection {
    private FarmlandTrampleProtection() {
    }

    @SubscribeEvent
    public static void onFarmlandTrample(final BlockEvent.FarmlandTrampleEvent event) {
        if (!BcFixesConfig.farmlandPreventTrample()) {
            return;
        }

        event.setCanceled(true);
    }
}
