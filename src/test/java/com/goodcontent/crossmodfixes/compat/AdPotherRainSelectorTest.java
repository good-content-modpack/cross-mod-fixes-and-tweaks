package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.mixin.adpother.LevelRendererMixin;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.junit.jupiter.api.Assertions.*;

final class AdPotherRainSelectorTest {
    @Test void namedAndSrgSelectorsKeepExactlyTwoTextureBinds() throws NoSuchMethodException {
        var hook = LevelRendererMixin.class.getDeclaredMethod("betterContentFixes$selectAcidRainTexture", CallbackInfo.class)
                .getAnnotation(Inject.class);
        assertNotNull(hook);
        assertArrayEquals(new String[] {"renderSnowAndRain(Lnet/minecraft/client/renderer/LightTexture;FDDD)V",
                "m_109703_(Lnet/minecraft/client/renderer/LightTexture;FDDD)V"}, hook.method());
        assertEquals(2, hook.require());
        assertEquals(2, hook.allow());
        assertFalse(hook.remap());
        assertEquals("Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V", hook.at()[0].target());
    }
}
