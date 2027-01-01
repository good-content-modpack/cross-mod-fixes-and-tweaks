package com.goodcontent.crossmodfixes.compat.epicfight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

public final class StyleEvents {
    private StyleEvents() {}

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        StyleDiscovery.damage(event);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var patch = EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch != null) StyleNetwork.sync(player, patch);
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        StyleState.copyOwnedForClone(event.getOriginal().getPersistentData(), event.getEntity().getPersistentData());
    }

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        GroundedBalance.reload(event.getServer().getResourceManager());
        resetCatalogue();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void reloadCommitted(OnDatapackSyncEvent event) {
        // Null is the post-reload broadcast, not the individual player's login.
        if (event.getPlayer() != null) return;
        GroundedBalance.reload(event.getPlayerList().getServer().getResourceManager());
        resetCatalogue();
        for (var player : event.getPlayerList().getPlayers()) {
            var patch = EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch != null) StyleNetwork.sync(player, patch);
        }
    }

    private static void resetCatalogue() {
        StyleCatalogue.invalidate();
        StyleDiscovery.clearPending();
    }
}
