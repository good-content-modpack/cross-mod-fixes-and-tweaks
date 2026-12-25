package com.goodcontent.crossmodfixes.client;

import com.goodcontent.crossmodfixes.mixin.epicfight.ConcurrentLinkAccess;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.ConcurrentLinkAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.gameasset.Animations;

/** Sample EF's native forward grip, not the low third-person hand. Never change gameplay poses. */
public final class FirstPersonToolPose {
    private FirstPersonToolPose() {}

    public static void adjust(LocalPlayerPatch patch, OpenMatrix4f[] poses, float partialTicks) {
        var player = patch.getOriginal();
        if (player.isUsingItem() || player.swinging) return;
        var animator = patch.getClientAnimator();
        // Attacks, mining, hand switches and dedicated stances can overlay an idle base.
        if (!animator.iterVisibleLayersUntilFalse(layer -> layer == animator.baseLayer)) return;
        var joint = patch.getParentJointOfHand(InteractionHand.MAIN_HAND);
        if (!"Tool_R".equals(joint.getName())) return;

        var base = animator.baseLayer.animationPlayer;
        var active = base.getAnimation();
        float time = Mth.lerp(partialTicks, base.getPrevElapsedTime(), base.getElapsedTime());
        Pose pose;
        if (active.get() instanceof ConcurrentLinkAnimation link) {
            // Equipment swaps keep both living clips advancing on the previous phase.
            var blend = (ConcurrentLinkAccess) link;
            pose = transition(blend.betterContent$source(), link, time, blend.betterContent$startsAt() + time);
        } else if (active.get() instanceof LinkAnimation link) {
            // Starting/stopping movement instead links to the next clip's authored start.
            pose = transition(link.getFromAnimation(), link, time, link.getNextStartTime());
        } else {
            var clip = grip(active);
            if (clip == null) return;
            pose = sample(clip, time);
        }
        if (pose == null || !pose.getJointTransformData().containsKey(joint.getName())) return;
        apply(poses, joint.getId(), patch.getArmature().getBoundTransformFor(pose, joint));
    }

    static void apply(OpenMatrix4f[] poses, int tool, OpenMatrix4f grip) {
        // Only the fresh first-person render array; the armature and cached pose remain shared.
        // The sword grip presents the back of an axe. Roll around Tool_R's local
        // shaft, not the camera/world axes, so reach and the animated pivot stay put.
        poses[tool] = new OpenMatrix4f(grip).rotateDeg(180.0F, Vec3f.Z_AXIS);
    }

    private static Pose transition(AssetAccessor<? extends DynamicAnimation> source, DynamicAnimation link,
                                   float time, float elapsed) {
        var from = grip(source);
        var to = grip(link.getRealAnimation());
        // In particular, leave recovery from a swing alone even when the destination is idle.
        if (from == null || to == null) return null;
        if (from == to) return sample(to, elapsed);
        float weight = link.getTotalTime() > 0 ? Mth.clamp(time / link.getTotalTime(), 0, 1) : 1;
        return Pose.interpolatePose(sample(from, elapsed), sample(to, elapsed), weight);
    }

    private static StaticAnimation grip(AssetAccessor<? extends DynamicAnimation> motion) {
        if (motion == Animations.BIPED_IDLE || motion == Animations.BIPED_KNEEL)
            return Animations.BIPED_HOLD_LIECHTENAUER.get();
        if (motion == Animations.BIPED_WALK || motion == Animations.BIPED_RUN || motion == Animations.BIPED_SNEAK)
            return Animations.BIPED_WALK_LIECHTENAUER.get();
        return null;
    }

    private static Pose sample(StaticAnimation clip, float elapsed) {
        float duration = clip.getTotalTime();
        return clip.getRawPose(duration > 0 ? elapsed % duration : 0);
    }
}
