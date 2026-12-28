package com.goodcontent.crossmodfixes.mixin.dynamictrees;

import com.ferreusveritas.dynamictrees.compat.season.NormalSeasonManager;
import com.goodcontent.crossmodfixes.compat.DynamicTreesSeasonContexts;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.ferreusveritas.dynamictrees.compat.season.NormalSeasonManager", remap = false)
public abstract class NormalSeasonManagerMixin {
    @Inject(method = "<init>*", at = @At("RETURN"), remap = false, require = 0)
    private void cross_mod_fixes$useConcurrentSeasonContextMap(final CallbackInfo ci) {
        DynamicTreesSeasonContexts.install(this, NormalSeasonManager.class,
                BcFixesConfig.dynamicTreesSeasonContextConcurrentMap());
    }
}
