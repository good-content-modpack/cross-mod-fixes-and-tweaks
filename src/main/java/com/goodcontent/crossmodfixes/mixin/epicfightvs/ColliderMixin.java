package com.goodcontent.crossmodfixes.mixin.epicfightvs;

import com.goodcontent.crossmodfixes.compat.epicfightvs.EpicFightVsAttackTransforms;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.joml.Matrix4d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

@Mixin(value = Collider.class, remap = false)
public abstract class ColliderMixin {
    @WrapOperation(method = "updateAndSelectCollideEntity", at = @At(value = "INVOKE",
            target = "Lyesman/epicfight/api/utils/math/OpenMatrix4f;createTranslation(FFF)Lyesman/epicfight/api/utils/math/OpenMatrix4f;"),
            require = 1, allow = 1)
    private OpenMatrix4f gc$keepMountedPoseLocal(float x, float y, float z, Operation<OpenMatrix4f> original,
            @Local(argsOnly = true) LivingEntityPatch<?> patch, @Share("mountedBasis") LocalRef<Matrix4d> basis) {
        basis.set(EpicFightVsAttackTransforms.mountedBasis(patch));
        return basis.get() == null ? original.call(x, y, z) : original.call(0F, 0F, 0F);
    }

    @ModifyArg(
            method = "updateAndSelectCollideEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lyesman/epicfight/api/collider/Collider;transform(Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V"
            ),
            index = 0,
            require = 1
    )
    private OpenMatrix4f betterContentFixes$transformMountedAttack(
            final OpenMatrix4f transform,
            @Local(argsOnly = true) final LivingEntityPatch<?> entityPatch,
            @Share("mountedBasis") LocalRef<Matrix4d> basis
    ) {
        var origin = entityPatch.getOriginal();
        return EpicFightVsAttackTransforms.shipToWorld(transform, basis.get(), origin.getX(), origin.getY(), origin.getZ());
    }
}
