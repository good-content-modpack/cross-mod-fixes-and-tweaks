package com.goodcontent.crossmodfixes.compat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfirmedCutWearTest {
    @Test void refusedCutKeepsVanillaWearAndSuccessfulInstantCutChargesOnlyOnce() {
        Object player = new Object(), stack = new Object();
        var applied = new ArrayList<Integer>();
        for (boolean result : new boolean[] {false, true}) {
            ConfirmedCutWear.breakBlock(player, 7, () -> {
                ConfirmedCutWear.mine(stack, () -> assertTrue(ConfirmedCutWear.defer(player, stack, 7, 0, 3, applied::add)));
                assertEquals(result ? List.of(0) : List.of(), applied, "No wear before native removal reports");
                ConfirmedCutWear.removed(7, result);
                ConfirmedCutWear.removed(7, !result);
                return true; // Forge's public Boolean does not report the native removal result.
            });
        }
        assertEquals(List.of(0, 3), applied);
    }

    @Test void nestedOrAbortedCallsCannotReuseAnotherMiningScope() {
        Object player = new Object(), stack = new Object();
        var applied = new ArrayList<Integer>();
        assertThrows(IllegalStateException.class, () -> ConfirmedCutWear.breakBlock(player, 1, () -> {
            ConfirmedCutWear.mine(stack, () -> {
                assertTrue(ConfirmedCutWear.defer(player, stack, 1, 1, 3, applied::add));
                ConfirmedCutWear.breakBlock(player, 2, () -> {
                    assertFalse(ConfirmedCutWear.defer(player, stack, 1, 1, 3, applied::add));
                    ConfirmedCutWear.removed(1, true);
                    return false;
                });
            });
            throw new IllegalStateException("native removal did not complete");
        }));
        ConfirmedCutWear.removed(1, true);
        assertEquals(List.of(), applied);
    }
}
