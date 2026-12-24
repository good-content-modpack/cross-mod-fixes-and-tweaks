package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;

public final class DaylightProtectionPolicy {
    private DaylightProtectionPolicy() {
    }

    public static boolean disablesSunBurnTick(final Mob mob) {
        return BcFixesConfig.mobsDisableSunBurnTick() && !(mob instanceof Phantom);
    }
}
