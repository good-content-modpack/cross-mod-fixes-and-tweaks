package com.bettercontent.bettercompatfixes.client;

import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.gameasset.Animations;

/** Camera-local correction for the low, trailing hand in Epic Fight's default standing pose. */
public final class FirstPersonToolPose {
    // Pivot near the shoulder, bringing the grip forward and slightly inboard. Keep idle sway.
    private static final OpenMatrix4f LIFT = OpenMatrix4f.createTranslation(-0.14F, 1.45F, -0.06F)
            .rotateDeg(50.0F, Vec3f.X_AXIS).translate(0.0F, -1.40F, 0.0F);

    private FirstPersonToolPose() {}

    public static void adjust(LocalPlayerPatch patch, OpenMatrix4f[] poses) {
        var player = patch.getOriginal();
        if (player.isUsingItem() || player.swinging) return;

        var animator = patch.getClientAnimator();
        // Motion alone can still be IDLE during an attack overlay. Exclude links and every
        // non-idle layer, including weapon-specific stances and the return from a swing.
        if (animator.currentMotion() != LivingMotions.IDLE || !animator.iterVisibleLayersUntilFalse(
                layer -> layer.animationPlayer.getAnimation() == Animations.BIPED_IDLE)) return;

        var joint = patch.getParentJointOfHand(InteractionHand.MAIN_HAND);
        if ("Tool_R".equals(joint.getName())) lift(poses, joint.getId());
    }

    static void lift(OpenMatrix4f[] poses, int tool) {
        // getPoseAsTransformMatrix returns a fresh render array, not the animator's cached pose.
        poses[tool] = OpenMatrix4f.mul(LIFT, poses[tool], null);
    }
}
