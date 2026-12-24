package com.bettercontent.bettercompatfixes.compat.epicfight;

import com.bettercontent.gameplaynotices.GameplayNotice;
import com.bettercontent.gameplaynotices.GameplayNotices;
import com.bettercontent.gameplaynotices.NoticeTheme;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Capture the native style before combat, but only credit damaging hits. */
public final class StyleDiscovery {
    private record Attack(StyleCatalogue.Entry entry, ItemStack weapon, long started) {}
    private static final WeakHashMap<ServerPlayerPatch, Attack> ATTACKS = new WeakHashMap<>();

    private StyleDiscovery() {}

    public static void observeAttackStart(ServerPlayerPatch patch) {
        ServerPlayer player = patch.getOriginal();
        if (player == null || player.level().isClientSide) return;
        ATTACKS.remove(patch);
        if (player.isPassenger() || !StyleState.selected(player, patch).isEmpty()) return;
        // The physical leading hand may be the offhand. EF capability lookups use animation hands.
        InteractionHand hand = patch.getPrimaryHand();
        ItemStack held = player.getItemInHand(hand).copy();
        if (held.isEmpty()) return;
        var capability = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
        if (capability == null || capability.isEmpty()) return;
        var entry = StyleCatalogue.observe(patch, held, capability);
        if (entry != null && !StyleState.learned(player, patch).contains(entry.id())) {
            ATTACKS.put(patch, new Attack(entry, player.getItemInHand(hand), player.level().getGameTime()));
        }
    }

    static void damage(LivingDamageEvent event) {
        if (!(event.getAmount() > 0) || !(event.getSource() instanceof EpicFightDamageSource source)
                || !(source.getDirectEntity() instanceof ServerPlayer player) || source.getEntity() != player
                || !source.isBasicAttack() || source.getAnimation() == null) return;
        var target = event.getEntity();
        if (target.isAlliedTo(player)) return;
        boolean hostile = target instanceof Enemy && !(target instanceof NeutralMob);
        if (!hostile && !(target instanceof Mob mob && mob.getTarget() == player)) return;

        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        var attack = ATTACKS.get(patch);
        if (attack == null || player.level().getGameTime() - attack.started() > 100
                || !StyleState.selected(player, patch).isEmpty()) return;
        // During damage EF places the striking stack in the physical main hand, even
        // for mirrored attacks. A secondary strike leaves the leader in the other hand.
        var weapon = patch.getAttackingHand() == InteractionHand.OFF_HAND
                ? player.getOffhandItem() : player.getMainHandItem();
        if (weapon != attack.weapon()) return;
        var entry = attack.entry();
        var motion = source.getAnimation().registryName();
        if (motion == null || !entry.animations().contains(motion)) return;
        ATTACKS.remove(patch);
        if (!StyleState.recordHit(player, entry, motion)) return;
        if (!StyleState.progress(player, entry).stream().allMatch(StyleProgress::landed)) {
            StyleNetwork.sync(player, patch);
            return;
        }
        if (!StyleState.learn(player, patch, entry)) return;

        GameplayNotices.send(player, new GameplayNotice("style:" + entry.id(), NoticeTheme.COMBAT,
                Component.translatable("message.better_compat_fixes.style_discovered", entry.name()),
                Component.translatable("message.better_compat_fixes.style_hint")));
        StyleNetwork.sync(player, patch);
    }
}
