package com.bettercontent.bettercompatfixes.mixin.minecraft;

import com.bettercontent.bettercompatfixes.client.CuttingRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class OffhandCuttingRendererMixin {
    // Epic Fight draws both hands from its HIGHEST-priority RenderHandEvent listener.
    // Replace the pair before that dispatch only for the duration of an actual cut.
    @Inject(method = {"renderHandsWithItems", "m_109314_"}, at = @At("HEAD"),
            remap = false, cancellable = true, require = 1)
    private void betterContentFixes$cut(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                                        LocalPlayer player, int light, CallbackInfo ci) {
        if (CuttingRenderer.render(player, partialTick, pose, buffers, light)) {
            buffers.endBatch();
            ci.cancel();
        }
    }
}
