package com.goodcontent.crossmodfixes.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CuriosOrdinaryAdmissionTest {
    @Test void ordinaryPlacementCanOnlyNarrowNativeAdmission() {
        assertFalse(CuriosSlotPolicy.ordinaryPlacement(false, 0, false, () -> fail("native veto must short-circuit")));
        assertFalse(CuriosSlotPolicy.ordinaryPlacement(true, 1, false, () -> fail("functional slot zero only")));
        assertFalse(CuriosSlotPolicy.ordinaryPlacement(true, 0, true, () -> fail("no cosmetic bypass")));
        assertFalse(CuriosSlotPolicy.ordinaryPlacement(true, 0, false, () -> false));
        assertTrue(CuriosSlotPolicy.ordinaryPlacement(true, 0, false, () -> true));
    }
}
