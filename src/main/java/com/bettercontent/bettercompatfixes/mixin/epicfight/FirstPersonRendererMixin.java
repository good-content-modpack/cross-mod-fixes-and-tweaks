package com.bettercontent.bettercompatfixes.mixin.epicfight;

import com.bettercontent.bettercompatfixes.client.FirstPersonLimbVisibility;
import com.bettercontent.bettercompatfixes.client.FirstPersonToolPose;
import com.bettercontent.bettercompatfixes.compat.TconCombatFirstPolicy;
import com.bettercontent.bettercompatfixes.config.BcFixesClientConfig;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.mesh.HumanoidMesh;
import yesman.epicfight.client.renderer.FirstPersonRenderer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

@Mixin(value = FirstPersonRenderer.class, remap = false)
public abstract class FirstPersonRendererMixin {
    @Unique private static final String RENDER = "render(Lnet/minecraft/client/player/LocalPlayer;Lyesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch;Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;IF)V";

    // Only the fallback pose, never Epic Fight's dedicated POV animations.
    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lyesman/epicfight/api/model/Armature;getPoseAsTransformMatrix(Lyesman/epicfight/api/animation/Pose;Z)[Lyesman/epicfight/api/utils/math/OpenMatrix4f;"),
            require = 1, allow = 1)
    private OpenMatrix4f[] betterContentFixes$animateHeldTool(OpenMatrix4f[] poses,
            @Local(argsOnly = true) LocalPlayerPatch player, @Local(argsOnly = true) float partialTicks) {
        if (player.getHoldingItemStack(InteractionHand.MAIN_HAND).is(TconCombatFirstPolicy.ADAPTIVE_TOOLS)) {
            FirstPersonToolPose.adjust(player, poses, partialTicks);
        }
        return poses;
    }

    @WrapOperation(
            method = RENDER,
            at = @At(
                    value = "INVOKE",
                    target = "Lyesman/epicfight/client/mesh/HumanoidMesh;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;IFFFFILyesman/epicfight/api/model/Armature;[Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V"),
            require = 2)
    private void betterContentFixes$hideFirstPersonPlayerLimbsBeforeDraw(
            final HumanoidMesh mesh,
            final PoseStack poseStack,
            final MultiBufferSource buffers,
            final RenderType renderType,
            final int packedLight,
            final float red,
            final float green,
            final float blue,
            final float alpha,
            final int overlay,
            final Armature armature,
            final OpenMatrix4f[] poses,
            final Operation<Void> original
    ) {
        final Runnable draw = () -> original.call(mesh, poseStack, buffers, renderType, packedLight,
                red, green, blue, alpha, overlay, armature, poses);
        if (BcFixesClientConfig.hideFirstPersonLimbs()) {
            FirstPersonLimbVisibility.withHiddenPlayerModel(mesh, draw);
        } else {
            draw.run();
        }
    }
}
