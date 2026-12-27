package com.goodcontent.crossmodfixes.compat;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

final class FeatureOrderSanitizerTest {
    private static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion();
        try {
            net.minecraft.server.Bootstrap.bootStrap();
        } catch (ExceptionInInitializerError error) {
            // The plain unit runner doesn't install the Forge ModLauncher network constructor.
            if (java.util.stream.Stream.iterate((Throwable) error, java.util.Objects::nonNull, Throwable::getCause)
                    .noneMatch(cause -> cause instanceof NoSuchMethodException && cause.getMessage() != null
                            && cause.getMessage().startsWith("net.minecraftforge.network.NetworkEvent"))) throw error;
        }
    }

    @Test
    void productionSanitizerRetainsIndexesOnEveryDeclaredStep() {
        bootstrap();
        Holder<ConfiguredFeature<?, ?>> config = Holder.direct(new ConfiguredFeature<>(Feature.NO_OP, NoneFeatureConfiguration.INSTANCE));
        var first = Holder.direct(new PlacedFeature(config, List.of()));
        var equal = Holder.direct(new PlacedFeature(config, List.of()));
        List<HolderSet<PlacedFeature>> declared = List.of(HolderSet.direct(first, equal), HolderSet.direct(equal));

        var sanitized = FeatureOrderSanitizer.deduplicate(declared);
        assertEquals(2, declared.get(0).size());
        assertEquals(1, sanitized.get(0).size());
        assertSame(first, sanitized.get(0).get(0));
        assertSame(declared.get(1), sanitized.get(1));
        var indexes = FeatureSorter.buildFeaturesPerStep(List.of("biome"), ignored -> sanitized, true);
        assertEquals(2, indexes.size());
        assertEquals(List.of(first.value()), indexes.get(0).features());
        assertEquals(List.of(equal.value()), indexes.get(1).features());
        assertEquals(0, indexes.get(0).indexMapping().applyAsInt(first.value()));
        assertEquals(0, indexes.get(1).indexMapping().applyAsInt(equal.value()));
    }

    @Test
    void cycleFallbackDoesNotReplaceAnUnrelatedNativeStepOrder() {
        bootstrap();
        Holder<ConfiguredFeature<?, ?>> config = Holder.direct(new ConfiguredFeature<>(Feature.NO_OP, NoneFeatureConfiguration.INSTANCE));
        var x = feature(config, 1);
        var y = feature(config, 2);
        var later = feature(config, 3);
        var earlier = feature(config, 4);
        var left = List.<HolderSet<PlacedFeature>>of(HolderSet.direct(x, y), HolderSet.direct(later));
        var right = List.<HolderSet<PlacedFeature>>of(HolderSet.direct(y, x), HolderSet.direct(earlier, later));
        var recovered = FeatureOrderSanitizer.recoverCyclicSteps(List.of("left", "right"), side -> side.equals("left") ? left : right, 2);
        assertEquals(List.of(x.value(), y.value()), recovered.get(0).features());
        assertEquals(List.of(earlier.value(), later.value()), recovered.get(1).features());
        assertEquals(0, recovered.get(1).indexMapping().applyAsInt(earlier.value()));
        assertEquals(1, recovered.get(1).indexMapping().applyAsInt(later.value()));
    }

    private static Holder<PlacedFeature> feature(Holder<ConfiguredFeature<?, ?>> config, int count) {
        return Holder.direct(new PlacedFeature(config, List.of(CountPlacement.of(count))));
    }

    @Test
    void removesLaterOccurrencesAcrossGenerationSteps() {
        final Object first = new Object();
        final Object second = new Object();
        final List<List<Object>> steps = List.of(List.of(first, second), List.of(first));

        final List<List<Object>> sanitized = FeatureOrderSanitizer.deduplicateByIdentity(steps, value -> value);

        assertEquals(2, sanitized.get(0).size());
        assertEquals(0, sanitized.get(1).size());
    }

    @Test
    void preservesTheOriginalListWhenNoFeatureRepeats() {
        final List<List<Object>> steps = List.of(List.of(new Object()), List.of(new Object()));

        assertSame(steps, FeatureOrderSanitizer.deduplicateByIdentity(steps, value -> value));
    }

    @Test
    void removesDistinctObjectsThatShareVanillasFeatureEquality() {
        final String first = new String("equal feature");
        final String equalButDistinct = new String("equal feature");
        final List<List<String>> steps = List.of(List.of(first), List.of(equalButDistinct));

        final List<List<String>> sanitized = FeatureOrderSanitizer.deduplicateByIdentity(steps, value -> value);

        assertSame(first, sanitized.get(0).get(0));
        assertEquals(0, sanitized.get(1).size());
    }
}
