package com.bettercontent.bettercompatfixes.compat.epicfight;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class StyleProgressTest {
    private final ResourceLocation first = new ResourceLocation("test:first");
    private final ResourceLocation second = new ResourceLocation("test:second");
    private final ResourceLocation dash = new ResourceLocation("test:dash");
    private final ResourceLocation air = new ResourceLocation("test:air");
    private final List<ResourceLocation> combo = List.of(first, first, second, dash, air);

    @Test
    void onlyDistinctNativeHitsCountAndBothFinishersAreRequired() {
        var hits = new CompoundTag();
        assertFalse(StyleProgress.record(hits, combo, new ResourceLocation("test:foreign")));
        assertTrue(StyleProgress.record(hits, combo, second));
        assertFalse(StyleProgress.record(hits, combo, second));
        assertTrue(StyleProgress.record(hits, combo, first));
        assertEquals(List.of(new StyleProgress(1, true), new StyleProgress(3, true),
                new StyleProgress(StyleProgress.DASH, false), new StyleProgress(StyleProgress.AIR, false)),
                StyleProgress.checklist(combo, hits));
        var restored = hits.copy();
        assertTrue(StyleProgress.record(restored, combo, air));
        assertFalse(StyleProgress.checklist(combo, restored).stream().allMatch(StyleProgress::landed));
        assertTrue(StyleProgress.record(restored, combo, dash));
        assertTrue(StyleProgress.checklist(combo, restored).stream().allMatch(StyleProgress::landed));
        assertFalse(StyleProgress.checklist(combo, hits).stream().allMatch(StyleProgress::landed));
    }

    @Test
    void sharedDashAndAirAnimationNeedsOnlyOneHit() {
        var hits = new CompoundTag();
        var shared = List.of(first, dash, dash);
        StyleProgress.record(hits, shared, dash);
        assertEquals(List.of(new StyleProgress(1, false), new StyleProgress(StyleProgress.DASH, true)),
                StyleProgress.checklist(shared, hits));
    }
}
