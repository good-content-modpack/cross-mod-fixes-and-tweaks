package com.goodcontent.crossmodfixes.compat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WindmillOutputTest {
    @Test void calmStopsAfterSmoothingAndRestartsWithoutChatter() {
        int wind = 32;
        for (int expected : new int[]{24, 16, 8, 0}) {
            wind = WindmillOutput.next(wind, 1.0e-5f);
            assertEquals(expected, wind);
        }
        assertEquals(0, WindmillOutput.next(wind, .03f));
        assertEquals(8, WindmillOutput.next(wind, 1));
        assertEquals(16, WindmillOutput.next(16, .5f));
        assertEquals(32, WindmillOutput.next(32, 2));
        assertEquals(8, WindmillOutput.next(8, Float.NaN));
    }
}
