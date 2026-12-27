package com.goodcontent.crossmodfixes.compat.epicfight;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

final class StyleSnapshotLimitsTest {
    @Test void sourcesAtAndAboveWireLimitProduceTheSameDeterministicProjection() {
        var atLimit = IntStream.range(0, 512).mapToObj(i -> id(String.format(java.util.Locale.ROOT, "source_%03d", i))).toList();
        var overflow = new ArrayList<>(atLimit);
        overflow.add(id("source_999"));
        Collections.reverse(overflow);
        assertEquals(atLimit, StyleSnapshotLimits.sources(atLimit));
        assertEquals(atLimit, StyleSnapshotLimits.sources(overflow));
        assertEquals(513, overflow.size(), "Display projection must not discard authoritative sources");
    }

    @Test void progressAndNamesHaveIndependentWireLimits() {
        var progress = IntStream.range(0, 4_097).mapToObj(i -> new StyleProgress(i, i % 2 == 0)).toList();
        var bounded = StyleSnapshotLimits.fitRow("id", "short", java.util.List.of(), progress, StyleSnapshotLimits.BODY_BUDGET);
        assertEquals(progress.subList(0, 4_096), bounded.progress());
        assertEquals(4_097, progress.size());
        assertEquals("a".repeat(120), StyleSnapshotLimits.name("a".repeat(121)));
        assertEquals("a".repeat(119), StyleSnapshotLimits.name("a".repeat(119) + "😀 suffix"));
    }

    @Test void metadataIsShedWithinTheByteBudgetWhileKeepingTheSelectionIdentity() {
        long identity = StyleSnapshotLimits.utfBytes("chosen") + StyleSnapshotLimits.utfBytes("Style") + 11;
        var result = StyleSnapshotLimits.fitRow("chosen", "Style", java.util.List.of(id("s")),
                java.util.List.of(new StyleProgress(0, true), new StyleProgress(1, false)), identity + 6);
        assertEquals("Style", result.name());
        assertEquals(java.util.List.of(new StyleProgress(0, true)), result.progress());
        assertEquals(java.util.List.of(), result.sources());
        assertEquals(identity + 6, result.bytes());
        assertNull(StyleSnapshotLimits.fitRow("chosen", "Style", java.util.List.of(), java.util.List.of(), identity - 1));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("fixture", path);
    }
}
