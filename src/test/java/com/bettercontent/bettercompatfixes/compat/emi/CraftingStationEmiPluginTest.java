package com.bettercontent.bettercompatfixes.compat.emi;

import net.minecraft.world.inventory.Slot;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CraftingStationEmiPluginTest {
    @Test void gridThenInventoryThenOnlyAccessibleStorage() {
        for (int count : new int[]{46, 73, 100}) {
            var slots = IntStream.range(0, count).mapToObj(i -> new Slot(null, i, 0, 0)).toList();
            var sources = CraftingStationEmiPlugin.sources(slots, slot -> slot == slots.get(10));
            assertEquals(slots.subList(0, 9), CraftingStationEmiPlugin.grid(slots));
            assertEquals(slots.subList(0, 9), sources.subList(0, 9));
            assertFalse(sources.contains(slots.get(9)));
            assertEquals(slots.subList(count - 36, count), sources.subList(9, 45));
            assertEquals(count == 46 ? 45 : 46, sources.size());
            if (count > 46) assertSame(slots.get(10), sources.get(45));
        }
    }

    @Test void missingStationDoesNotExposePlayerSlotsAsGrid() {
        var slots = IntStream.range(0, 36).mapToObj(i -> new Slot(null, i, 0, 0)).toList();
        assertTrue(CraftingStationEmiPlugin.grid(slots).isEmpty());
        assertTrue(CraftingStationEmiPlugin.sources(slots, slot -> true).isEmpty());
    }
}
