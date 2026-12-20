package com.bettercontent.bettercompatfixes.mixin.weather2;

import com.bettercontent.bettercompatfixes.compat.Weather2Cloud;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "extendedrenderer.particle.entity.EntityRotFX", remap = false)
public abstract class CloudProjectionMixin implements Weather2Cloud {
    @Unique private boolean better_compat_fixes$cloud;

    @Override
    public void better_compat_fixes$markCloud() {
        better_compat_fixes$cloud = true;
    }

    @Override
    public boolean better_compat_fixes$isCloud() {
        return better_compat_fixes$cloud;
    }

    // Scale all four camera-relative vertices about the eye by the same factor. This
    // keeps angular size and bearing constant as the camera turns, even past vanilla depth.
    @WrapOperation(method = {"render", "m_5744_"}, remap = false, require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;add(FFF)Lorg/joml/Vector3f;", remap = false))
    private Vector3f better_compat_fixes$cloudVertex(Vector3f corner, float x, float y, float z, Operation<Vector3f> original) {
        Vector3f vertex = original.call(corner, x, y, z);
        if (!better_compat_fixes$cloud) return vertex;
        float scale = Weather2Cloud.scale(Vector3f.length(x, y, z), Minecraft.getInstance().gameRenderer.getDepthFar());
        return scale == 1.0F ? vertex : vertex.mul(scale);
    }
}
