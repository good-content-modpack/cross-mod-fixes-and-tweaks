package com.goodcontent.crossmodfixes.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

final class StyleEntryPersistenceTest {
    @Test
    void mergingSavedSourcesPreservesOrderAndReusesUnchangedEntries() {
        var first = new ResourceLocation("test:first");
        var second = new ResourceLocation("test:second");
        var third = new ResourceLocation("test:third");
        var original = new StyleCatalogue.Entry("id", "Style", List.of(), Set.of(first));
        var merged = original.withSources(new java.util.LinkedHashSet<>(List.of(second, first, third)));
        assertEquals(List.of(first, second, third), List.copyOf(merged.sources()));
        assertEquals(Set.of(first), original.sources());
        assertSame(merged, merged.withSources(Set.of(third, second)));
        assertThrows(UnsupportedOperationException.class, () -> merged.sources().clear());
    }

    @Test
    void restoresObservedToolComboAfterCatalogueRebuild() {
        var motions = List.of(new ResourceLocation("epicfight", "tool_first"),
                new ResourceLocation("epicfight", "tool_second"),
                new ResourceLocation("epicfight", "tool_finisher"));
        var original = new StyleCatalogue.Entry(StyleCatalogue.idFor(motions), "Tinker longsword",
                motions, Set.of(new ResourceLocation("tconstruct", "longsword")));

        var saved = StyleState.encodeEntry(original);

        assertEquals(original, StyleState.decodeEntry(original.id(), saved));
        assertNull(StyleState.decodeEntry("wrong", saved));
    }
}
