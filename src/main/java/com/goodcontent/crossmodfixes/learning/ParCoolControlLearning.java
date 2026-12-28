package com.goodcontent.crossmodfixes.learning;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Emits learning evidence only after ParCool has accepted and started a configured custom action. */
public final class ParCoolControlLearning {
    private ParCoolControlLearning() {
    }

    @SubscribeEvent
    public static void onActionStarted(final ParCoolActionEvent.Start.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        final String actionId = event.getAction().getEntry().id().toString();
        if (DistinctControlEpisode.qualifies(actionId)) {
            CustomControlEpisodes.record(player, actionId);
        }
    }
}
