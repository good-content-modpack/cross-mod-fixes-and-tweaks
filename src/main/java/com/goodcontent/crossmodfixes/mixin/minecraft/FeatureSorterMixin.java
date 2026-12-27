package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.FeatureOrderSanitizer;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

@Mixin(FeatureSorter.class)
public abstract class FeatureSorterMixin {
    // Keep both the named fixture and reobfuscated 1.20.1 targets explicit.
    @WrapMethod(method = {"buildFeaturesPerStep", "m_220603_"}, remap = false, require = 1, allow = 1)
    private static <T> List<FeatureSorter.StepFeatureData> betterContentFixes$removeRepeatedPlacedFeatures(
            final List<T> sources,
            final Function<T, List<HolderSet<PlacedFeature>>> features,
            final boolean indexFeatures,
            final Operation<List<FeatureSorter.StepFeatureData>> original
    ) {
        final Map<T, List<HolderSet<PlacedFeature>>> sanitized = new IdentityHashMap<>();
        int stepCount = 0;
        for (final T source : sources) {
            final List<HolderSet<PlacedFeature>> steps = FeatureOrderSanitizer.deduplicate(features.apply(source));
            sanitized.put(source, steps);
            stepCount = Math.max(stepCount, steps.size());
        }
        try {
            return original.call(sources, (Function<T, List<HolderSet<PlacedFeature>>>) sanitized::get, indexFeatures);
        } catch (final IllegalStateException cycle) {
            // Native diagnostic retries pass false. They must report the actual cycle,
            // not recursively recover an invalid subset and hide the cause.
            if (!indexFeatures || !FeatureOrderSanitizer.isCycle(cycle)) throw cycle;
            return FeatureOrderSanitizer.recoverCyclicSteps(sources, sanitized::get, stepCount);
        }
    }
}
