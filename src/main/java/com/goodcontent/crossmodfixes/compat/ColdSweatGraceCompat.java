package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.momosoftworks.coldsweat.util.registries.ModEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID)
public final class ColdSweatGraceCompat {
    private static final int RESPAWN_GRACE_TICKS = 20 * 120;
    private static final String GIVEN_GRACE_TAG = "GivenGracePeriod";
    private static final String ONBOARDING_COMPLETE_TAG = "tmp.onboarding_complete";
    private static final String RESPAWN_GRACE_GRANTED_TAG = "cross_mod_fixes:death_grace_granted";

    private ColdSweatGraceCompat() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerJoinLevel(EntityJoinLevelEvent event) {
        if (!ModList.get().isLoaded("cold_sweat") || !ModList.get().isLoaded("scout_your_spawn")) return;
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer player)) return;
        // An absent Scout marker is not proof of onboarding: existing and cloned saves can lack it.
        if (confirmedOnboarding(player.getPersistentData())) {
            player.getPersistentData().putBoolean(GIVEN_GRACE_TAG, true);
            player.removeEffect(ModEffects.GRACE);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!ModList.get().isLoaded("cold_sweat")) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || !grantsDeathGrace(event.isEndConquered())) return;
        player.addEffect(new MobEffectInstance(ModEffects.GRACE, RESPAWN_GRACE_TICKS, 0, false, false, true));
        rememberDeathGrace(player.getPersistentData());
    }

    static boolean confirmedOnboarding(CompoundTag data) {
        return data.contains(ONBOARDING_COMPLETE_TAG, Tag.TAG_BYTE)
                && data.getByte(ONBOARDING_COMPLETE_TAG) == 0
                && !data.getCompound(Player.PERSISTED_NBT_TAG).getBoolean(RESPAWN_GRACE_GRANTED_TAG);
    }

    static boolean grantsDeathGrace(boolean isEndConquered) { return !isEndConquered; }

    static void rememberDeathGrace(CompoundTag data) {
        data.putBoolean(GIVEN_GRACE_TAG, true);
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(RESPAWN_GRACE_GRANTED_TAG, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }
}
