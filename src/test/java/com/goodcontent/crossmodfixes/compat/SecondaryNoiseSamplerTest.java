package com.goodcontent.crossmodfixes.compat;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

final class SecondaryNoiseSamplerTest {
    @Test
    void inclusiveNoiseEndpointKeepsLastStratumAndAllValidSelections() {
        var stones = List.of(new Object(), new Object(), new Object(), new Object());
        for (int i = 0; i < stones.size(); i++) assertSame(stones.get(i), HyleSecondaryStone.select(stones, i));
        // Build 198, chunk (5628, 4): Hyle requested index 4 of 4.
        assertSame(stones.get(3), HyleSecondaryStone.select(stones, 4));
        assertSame(stones.get(0), HyleSecondaryStone.select(stones, -1));
        assertSame(stones.get(0), HyleSecondaryStone.select(stones.subList(0, 1), 1));
        assertThrows(IndexOutOfBoundsException.class, () -> HyleSecondaryStone.select(List.of(), 0));
    }
}
