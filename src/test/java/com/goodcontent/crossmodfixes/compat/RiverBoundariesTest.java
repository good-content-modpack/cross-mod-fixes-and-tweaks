package com.goodcontent.crossmodfixes.compat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RiverBoundariesTest {
    @Test void onlyAPathWithALowerOutsideNodeMakesTheLakeRenewable() {
        // Provider order is outlet -> head. The outside flat section is not evidence by itself.
        assertFalse(RiverBoundaries.downhillOutlet(3, new int[]{65, 65, 65}, 65, i -> i == 2));
        assertTrue(RiverBoundaries.downhillOutlet(3, new int[]{64, 65, 65}, 65, i -> i == 2));
        assertFalse(RiverBoundaries.downhillOutlet(3, new int[]{65, 64, 65}, 65, i -> i > 0));
    }
}
