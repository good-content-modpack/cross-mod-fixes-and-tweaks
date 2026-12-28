package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.hudnotifications.GameplayNotice;
import com.goodcontent.hudnotifications.GameplayNotices;
import com.goodcontent.hudnotifications.NoticeTheme;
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
    private record Attack(StyleCatalogue.Entry entry, ItemStack weapon, ItemStack secondary, long started) {}
    private static final WeakHashMap<ServerPlayerPatch, Attack> ATTACKS = new WeakHashMap<>();

    private StyleDiscovery() {}

    static void clearPending() { ATTACKS.clear(); }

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
        if (entry != null && !StyleState.hasLearned(player, patch, entry.id())) {
            var secondary = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
            ATTACKS.put(patch, new Attack(entry, player.getItemInHand(hand), secondary, player.level().getGameTime()));
        }
    }

    static void damage(LivingDamageEvent event) {
        var damage = event.getSource();
        if (!(event.getAmount() > 0) || !(damage.getDirectEntity() instanceof ServerPlayer player)
                || damage.getEntity() != player) return;
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) return;
        // Some tools construct their own player damage source inside PlayerPatch.attack.
        // Only use the synchronous EF attack context, never a recently played animation.
        var source = damage instanceof EpicFightDamageSource epic ? epic
                : damage.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                        ? patch.getEpicFightDamageSource() : null;
        if (source == null || !source.isBasicAttack() || source.getAnimation() == null) return;
        var target = event.getEntity();
        if (target.isAlliedTo(player)) return;
        boolean hostile = target instanceof Enemy && !(target instanceof NeutralMob);
        if (!hostile && !(target instanceof Mob mob && mob.getTarget() == player)) return;

        var attack = ATTACKS.get(patch);
        if (attack == null || player.level().getGameTime() - attack.started() > 100
                || !StyleState.selected(player, patch).isEmpty()) return;
        // During damage EF places the striking stack in the physical main hand, even
        // for mirrored attacks. A secondary strike leaves the leader in the other hand.
        // EF 20.15.5's server animator can return null from getAttackingHand:
        // findFor checks the accessor class. Confirm the swap by both stack identities.
        var phase = patch.getAttackingHand();
        boolean secondary = phase == InteractionHand.OFF_HAND || (phase == null
                && player.getOffhandItem() == attack.weapon() && player.getMainHandItem() == attack.secondary());
        if (!strikingSetupMatches(secondary, player.getMainHandItem(), player.getOffhandItem(),
                attack.weapon(), attack.secondary())) return;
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
                Component.translatable("message.cross_mod_fixes.style_discovered", entry.name()),
                Component.translatable("message.cross_mod_fixes.style_hint")));
        StyleNetwork.sync(player, patch);
    }

    static boolean strikingSetupMatches(boolean secondary, Object main, Object offhand, Object leader, Object capturedSecondary) {
        return secondary ? offhand == leader && main == capturedSecondary : main == leader;
    }
}
