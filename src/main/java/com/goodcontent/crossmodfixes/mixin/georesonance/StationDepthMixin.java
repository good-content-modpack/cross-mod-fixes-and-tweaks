package com.goodcontent.crossmodfixes.mixin.georesonance;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "net.goldskinmc.creategeoresonance.seismic.SeismicStationBlockEntity", remap = false)
public abstract class StationDepthMixin {
    // Neutralize only the vanilla floor. The next max() uses the actual dimension floor.
    @ModifyConstant(method = "generateMapEntries", constant = @Constant(intValue = -64), require = 1, allow = 1)
    private int goodcontent$removeVanillaFloor(int vanillaFloor) {
        return Integer.MIN_VALUE;
    }
}
