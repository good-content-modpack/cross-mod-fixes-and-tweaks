package com.goodcontent.crossmodfixes.compat.epicfightvs;

import org.joml.Matrix4d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.entity.ShipMountedToData;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public final class EpicFightVsAttackTransforms {
    private EpicFightVsAttackTransforms() {
    }

    public static Matrix4d mountedBasis(final LivingEntityPatch<?> entityPatch) {
        final ShipMountedToData mounted = VSGameUtilsKt.getShipMountedToData(entityPatch.getOriginal(), null);
        return mounted == null ? null : EpicFightVsTransformMath.toEpicFightBasis(
                mounted.getShipMountedTo().getTransform().getShipToWorld());
    }

    public static OpenMatrix4f shipToWorld(OpenMatrix4f local, Matrix4d basis, double x, double y, double z) {
        if (basis == null) return local;
        // The native position was omitted before its first float conversion. Keep
        // the exact shipyard pivot and native local pose until the final world matrix.
        final Matrix4d converted = new Matrix4d(basis).translate(-x, y, -z).mul(new Matrix4d(
                local.m00, local.m01, local.m02, local.m03, local.m10, local.m11, local.m12, local.m13,
                local.m20, local.m21, local.m22, local.m23, local.m30, local.m31, local.m32, local.m33));
        return local.load(new OpenMatrix4f(
                (float) converted.m00(), (float) converted.m01(), (float) converted.m02(), (float) converted.m03(),
                (float) converted.m10(), (float) converted.m11(), (float) converted.m12(), (float) converted.m13(),
                (float) converted.m20(), (float) converted.m21(), (float) converted.m22(), (float) converted.m23(),
                (float) converted.m30(), (float) converted.m31(), (float) converted.m32(), (float) converted.m33()
        ));
    }
}
