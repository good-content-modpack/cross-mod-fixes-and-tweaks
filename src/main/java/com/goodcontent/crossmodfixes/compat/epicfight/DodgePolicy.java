package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener.EventType;

public final class DodgePolicy {
    private static final UUID LISTENER = UUID.fromString("7e1886d4-d66a-4fd9-8798-41c1d99b31c7");

    private DodgePolicy() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        // Both sides: prevent rebound Roll/Step casts without deleting learned skills
        // or preventing the separate knockdown wake-up action.
        EpicFightCapabilities.getPlayerPatchAsOptional(player).ifPresent(patch ->
                patch.getEventListener().addEventListener(EventType.SKILL_CAST_EVENT, LISTENER, cast -> {
                    if (cast.getSkillContainer().getSlot() == SkillSlots.DODGE) cast.setCanceled(true);
                }));
    }

    public static boolean locked(Player player) {
        var patch = EpicFightCapabilities.getPlayerPatch(player);
        if (patch == null) return false;
        var state = patch.getEntityState();
        return state.movementLocked() || state.knockDown();
    }
}
