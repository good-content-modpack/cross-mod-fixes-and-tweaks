package com.goodcontent.crossmodfixes.mixin.georesonance;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "net.goldskinmc.creategeoresonance.seismic.SeismicStationMountedRuntime", remap = false)
public abstract class MountedStationDepthMixin {
    // Contraptions record their own maps; keep their dimension clamp just as on fixed stations.
    @ModifyConstant(method = "generateMapEntries", constant = @Constant(intValue = -64), require = 1, allow = 1)
    private static int goodcontent$removeVanillaFloor(int vanillaFloor) {
        return Integer.MIN_VALUE;
    }
}
