package com.goodcontent.crossmodfixes.mixin.hyle;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "lilypuree.hyle.world.feature.gen.RoughNoiseSampler", remap = false)
public abstract class RoughNoiseSamplerMixin {
    @Redirect(
            method = "selectTertiary",
            at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;"),
            remap = false)
    private Object cross_mod_fixes$safeTertiaryListGet(final List<?> list, final int index) {
        if (!BcFixesConfig.hyleSafeTertiarySelection()) {
            return list.get(index);
        }

        final int size = list.size();
        if (size <= 0) {
            return list.get(index);
        }

        return list.get(Math.floorMod(index, size));
    }
}
