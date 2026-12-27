package com.goodcontent.crossmodfixes.gametest;

import java.util.HashMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import top.theillusivec4.curios.api.SlotResult;

import static org.junit.jupiter.api.Assertions.*;

class ScopedCurioPredicatesTest {
    @Test void fixtureCanRunTwiceAndCannotRetireAnotherOwnersKeyOnFailure() {
        var map = new HashMap<ResourceLocation, Predicate<SlotResult>>();
        var water = ResourceLocation.fromNamespaceAndPath("water_collection", "water_bottle");
        var bottle = ResourceLocation.fromNamespaceAndPath("water_collection", "empty_bottle");
        Predicate<SlotResult> fixture = result -> true;
        Predicate<SlotResult> provider = result -> false;
        map.put(bottle, provider);
        for (int attempt = 0; attempt < 2; attempt++) {
            assertThrows(IllegalStateException.class, () -> {
                try (var predicates = new ScopedCurioPredicates(map)) {
                    predicates.add(water, fixture);
                    assertSame(fixture, map.get(water));
                    predicates.add(bottle, fixture);
                }
            });
            assertFalse(map.containsKey(water));
            assertSame(provider, map.get(bottle));
        }
        try (var predicates = new ScopedCurioPredicates(map)) {
            predicates.add(water, fixture);
            map.put(water, provider); // Another owner replaces the exact fixture entry.
        }
        assertSame(provider, map.get(water));
    }
}
