package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.MainFrameAnimation;
import yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent.Causal;
import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/** Changes only basic combo selection and collision resolution, never the held capability. */
public final class StyleCombat {
    private StyleCombat() {}

    public static List<AnimationAccessor<? extends AttackAnimation>> combo(
            CapabilityItem capability, PlayerPatch<?> patch) {
        var nativeCombo = capability.getAutoAttackMotion(patch);
        if (!(patch instanceof ServerPlayerPatch serverPatch) || !(patch.getOriginal() instanceof ServerPlayer player)
                || !StyleCatalogue.melee(capability)) return nativeCombo;
        var alternate = playable(StyleState.selectedEntry(player, serverPatch));
        return alternate.isEmpty() ? nativeCombo : alternate;
    }

    static List<AnimationAccessor<? extends AttackAnimation>> playable(StyleCatalogue.Entry entry) {
        if (entry == null) return List.of();
        return resolveAll(entry.animations(), AnimationManager::<AttackAnimation>byKey,
                accessor -> (Object) accessor.get() instanceof AttackAnimation);
    }

    static <T> List<T> resolveAll(List<ResourceLocation> keys, Function<ResourceLocation, T> resolve, Predicate<T> usable) {
        if (keys.size() < 3 || keys.size() > StyleSnapshotLimits.MAX_MOTIONS) return List.of();
        var resolved = new ArrayList<T>(keys.size());
        for (var key : keys) {
            T motion = resolve.apply(key);
            if (motion == null || !usable.test(motion)) return List.of();
            resolved.add(motion);
        }
        return List.copyOf(resolved);
    }

    /** The native capability handler validates against the held weapon, not the selected style. */
    public static int counter(CapabilityItem capability, Causal cause, PlayerPatch<?> patch,
            AnimationAccessor<? extends MainFrameAnimation> animation, int next) {
        if (cause != Causal.TIME_EXPIRED && StyleCatalogue.melee(capability)
                && patch instanceof ServerPlayerPatch serverPatch && patch.getOriginal() instanceof ServerPlayer player) {
            var motions = playable(StyleState.selectedEntry(player, serverPatch));
            Integer selected = StyleComboPolicy.counter(motions, animation, next);
            if (selected != null) return selected;
        }
        // Keep weapon-specific handling for unrelated actions, default style and timeouts.
        return capability.handleComboCounter(cause, patch, animation, next);
    }

    public static List<Entity> collide(Collider authored, LivingEntityPatch<?> patch,
            AttackAnimation animation, float prev, float current, Joint joint, float partial) {
        Collider used = authored;
        if (patch instanceof ServerPlayerPatch serverPatch && patch.getOriginal() instanceof ServerPlayer player) {
            var entry = StyleState.selectedEntry(player, serverPatch);
            if (!playable(entry).isEmpty() && entry.animations().contains(animation.getRegistryName())) {
                Collider held = patch.getColliderMatching(InteractionHand.MAIN_HAND);
                if (held != null) used = held;
            }
        }
        return used.updateAndSelectCollideEntity(patch, animation, prev, current, joint, partial);
    }
}
