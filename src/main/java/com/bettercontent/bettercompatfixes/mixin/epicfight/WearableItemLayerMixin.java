package com.bettercontent.bettercompatfixes.mixin.epicfight;

import com.bettercontent.bettercompatfixes.config.BcFixesClientConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;

@Mixin(value = WearableItemLayer.class, remap = false)
public abstract class WearableItemLayerMixin {
    @Shadow @Final private boolean firstPersonModel;

    // EF 20.15.5's dedicated first-person layer renders only chest-piece arms.
    // Skip the whole pass before rebaking, trims and glint. No shared mesh mutation.
    @Inject(method = "renderLayer(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I[Lyesman/epicfight/api/utils/math/OpenMatrix4f;FFFF)V",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void betterContentFixes$hideFirstPersonArmorLimbsBeforeDraw(CallbackInfo ci) {
        if (firstPersonModel && BcFixesClientConfig.hideFirstPersonLimbs()) ci.cancel();
    }
}
