package com.bettercontent.bettercompatfixes.mixin.weather2;

import com.bettercontent.bettercompatfixes.compat.Weather2Cloud;
import extendedrenderer.particle.entity.EntityRotFX;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "extendedrenderer.ParticleManagerExtended", remap = false)
public abstract class CloudCullingMixin {
    // EntityRotFX.move also calls this getter and writes the result back to bbRender.
    // Only the frustum test may see the camera-relative projection.
    @Redirect(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"
            + "Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;)V",
            require = 1, allow = 1, remap = false,
            at = @At(value = "INVOKE", target = "Lextendedrenderer/particle/entity/EntityRotFX;getBoundingBoxForRender(F)Lnet/minecraft/world/phys/AABB;"))
    private AABB better_compat_fixes$cloudBounds(EntityRotFX particle, float partialTick) {
        AABB box = particle.getBoundingBoxForRender(partialTick);
        if (!(particle instanceof Weather2Cloud cloud) || !cloud.better_compat_fixes$isCloud()) return box;
        var renderer = Minecraft.getInstance().gameRenderer;
        return Weather2Cloud.project(box, renderer.getMainCamera().getPosition(), renderer.getDepthFar());
    }
}
