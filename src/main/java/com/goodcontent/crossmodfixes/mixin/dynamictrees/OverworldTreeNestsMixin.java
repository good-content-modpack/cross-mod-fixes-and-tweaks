package com.goodcontent.crossmodfixes.mixin.dynamictrees;

import com.ferreusveritas.dynamictrees.systems.genfeature.BeeNestGenFeature;
import com.ferreusveritas.dynamictrees.systems.genfeature.GenFeature;
import com.ferreusveritas.dynamictrees.systems.genfeature.GenFeatures;
import com.ferreusveritas.dynamictrees.systems.genfeature.context.PostGenerationContext;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Give hosts without a nest feature a single native branch-pit search on new terrain only. */
@Mixin(value = Species.class, remap = false)
abstract class OverworldTreeNestsMixin {
    @Inject(method = "postGeneration", at = @At("TAIL"), require = 1)
    private void goodContent$starterNest(PostGenerationContext tree, CallbackInfo ci) {
        if (!tree.isWorldGen() || !(tree.level() instanceof ServerLevelAccessor server)
                || server.getLevel().dimension() != Level.OVERWORLD) return;
        for (var config : tree.species().getGenFeatures()) {
            if (config.getGenFeature() instanceof BeeNestGenFeature) return;
        }
        // Roll before allocating. Native biome odds are zero in many of these new habitats.
        if (tree.random().nextFloat() >= .02f) return;
        GenFeatures.BEE_NEST.getDefaultConfiguration().copy()
                .with(BeeNestGenFeature.WORLD_GEN_CHANCE_FUNCTION, (level, pos) -> 1.0)
                .generate(GenFeature.Type.POST_GENERATION, tree);
    }
}
