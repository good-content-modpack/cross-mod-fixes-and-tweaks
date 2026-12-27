package com.goodcontent.crossmodfixes.mixin.hyle;

import com.goodcontent.crossmodfixes.compat.HyleSecondaryStone;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "lilypuree.hyle.world.feature.gen.SecondaryNoiseSampler", remap = false)
public abstract class SecondaryNoiseSamplerMixin {
    @Redirect(method = "select(F)Llilypuree/hyle/world/feature/gen/StoneType;",
            at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;"),
            remap = false, require = 1, allow = 1)
    private Object cross_mod_fixes$secondaryStone(List<?> stones, int index) {
        return HyleSecondaryStone.select(stones, index);
    }
}
