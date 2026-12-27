package com.goodcontent.crossmodfixes.mixin.adpother;

import com.endertech.minecraft.mods.adpother.renderers.AcidRain;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(
            method = {
                    "renderSnowAndRain(Lnet/minecraft/client/renderer/LightTexture;FDDD)V",
                    "m_109703_(Lnet/minecraft/client/renderer/LightTexture;FDDD)V"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V",
                    shift = At.Shift.AFTER,
                    remap = false
            ),
            require = 2,
            allow = 2,
            remap = false
    )
    private void betterContentFixes$selectAcidRainTexture(final CallbackInfo ci) {
        AcidRain.onVanillaTextureBinding();
    }
}
