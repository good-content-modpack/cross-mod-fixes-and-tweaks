package com.goodcontent.crossmodfixes.compat;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Removes duplicate nodes within each step without dropping a biome's feature from any step. */
public final class FeatureOrderSanitizer {
    private FeatureOrderSanitizer() {
    }

    public static List<HolderSet<PlacedFeature>> deduplicate(
            final List<HolderSet<PlacedFeature>> steps
    ) {
        final List<HolderSet<PlacedFeature>> sanitized = new ArrayList<>(steps.size());
        boolean changed = false;
        for (final HolderSet<PlacedFeature> step : steps) {
            // Vanilla's graph node includes the step as well as the feature index.
            // The biome still references this feature on every declared step.
            final Object2IntOpenHashMap<PlacedFeature> indexes = new Object2IntOpenHashMap<>();
            indexes.defaultReturnValue(-1);
            final List<Holder<PlacedFeature>> retained = new ArrayList<>();
            for (final Holder<PlacedFeature> holder : step) {
                final int previous = indexes.putIfAbsent(holder.value(), indexes.size());
                if (previous == -1) retained.add(holder);
                else changed = true;
            }
            sanitized.add(retained.size() == step.size() ? step : HolderSet.direct(retained));
        }
        return changed ? List.copyOf(sanitized) : steps;
    }

    public static boolean isCycle(IllegalStateException failure) {
        return failure.getMessage() != null && failure.getMessage().startsWith("Feature order cycle found");
    }

    /** A feature graph cannot have an edge from a later step back to an earlier step. */
    public static <T> List<FeatureSorter.StepFeatureData> recoverCyclicSteps(
            List<T> sources, Function<T, List<HolderSet<PlacedFeature>>> features, int stepCount
    ) {
        var result = new ArrayList<FeatureSorter.StepFeatureData>(stepCount);
        for (int step = 0; step < stepCount; step++) {
            final int stepIndex = step;
            final Function<T, List<HolderSet<PlacedFeature>>> oneStep = source -> {
                var steps = features.apply(source);
                return stepIndex < steps.size() ? List.of(steps.get(stepIndex)) : List.of();
            };
            try {
                var vanilla = FeatureSorter.buildFeaturesPerStep(sources, oneStep, false);
                result.add(vanilla.isEmpty() ? new FeatureSorter.StepFeatureData(List.of(), ignored -> -1) : vanilla.get(0));
            } catch (IllegalStateException failure) {
                if (!isCycle(failure)) throw failure;
                // The original first-seen fallback is limited to the inconsistent step.
                var indexes = new Object2IntOpenHashMap<PlacedFeature>();
                indexes.defaultReturnValue(-1);
                var ordered = new ArrayList<PlacedFeature>();
                for (T source : sources) {
                    var steps = oneStep.apply(source);
                    if (steps.isEmpty()) continue;
                    for (var holder : steps.get(0)) {
                        var value = holder.value();
                        if (indexes.putIfAbsent(value, indexes.size()) == -1) ordered.add(value);
                    }
                }
                result.add(new FeatureSorter.StepFeatureData(List.copyOf(ordered), indexes::getInt));
            }
        }
        return List.copyOf(result);
    }

    static <T> List<List<T>> deduplicateByIdentity(
            final List<List<T>> steps,
            final Function<T, ?> identity
    ) {
        final Set<Object> seen = new HashSet<>();
        final List<List<T>> sanitized = new ArrayList<>(steps.size());
        boolean changed = false;

        for (final List<T> step : steps) {
            final List<T> retained = new ArrayList<>(step.size());
            for (final T value : step) {
                if (seen.add(identity.apply(value))) {
                    retained.add(value);
                } else {
                    changed = true;
                }
            }
            sanitized.add(retained.size() == step.size() ? step : List.copyOf(retained));
        }
        return changed ? List.copyOf(sanitized) : steps;
    }
}
