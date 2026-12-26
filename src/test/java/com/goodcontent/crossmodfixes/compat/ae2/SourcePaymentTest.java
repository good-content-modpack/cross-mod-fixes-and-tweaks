package com.goodcontent.crossmodfixes.compat.ae2;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SourcePaymentTest {
    private static final double RATE = 2 / SourcePayment.FE_PER_SOURCE;

    private static final class Balance implements SourcePayment.Account {
        double value;
        int reserves;
        Balance(double source) { value = source; }
        public double available() { return value; }
        public double reserve(double amount) {
            reserves++;
            double held = Math.min(value, Math.ceil(amount));
            value -= held;
            return held;
        }
        public void settle(double held, double spent) { value += held - spent; }
    }

    @Test void fractionalIdleAndOutage() {
        var jar = new Balance(20);
        for (int tick = 0; tick < 40; tick++) {
            assertEquals(8, SourcePayment.draw(8, RATE, false, List.of(jar), n -> n));
            assertEquals(20 - (tick + 1) * .5, jar.value);
        }
        assertEquals(0, SourcePayment.draw(8, RATE, false, List.of(jar), n -> fail("free work")));
    }

    @Test void simulationAndShortProviderDraw() {
        var first = new Balance(1);
        var second = new Balance(3);
        var supply = List.<SourcePayment.Account>of(first, second);
        assertEquals(32, SourcePayment.draw(100, RATE * 2, true, supply, n -> n));
        assertEquals(0, first.reserves + second.reserves);
        assertEquals(10, SourcePayment.draw(100, RATE * 2, false, supply, n -> {
            assertEquals(32, n);
            assertEquals(0, SourcePayment.draw(10, RATE, false, supply, inner -> fail("double spend")));
            return 10;
        }));
        assertEquals(0, first.value);
        assertEquals(2.75, second.value);
    }

    @Test void noPowerAndInterruptedOperationRefund() {
        var jar = new Balance(12);
        assertEquals(0, SourcePayment.draw(90, RATE, false, List.of(jar), n -> 0));
        assertEquals(12, jar.value);
        assertThrows(IllegalStateException.class, () -> SourcePayment.draw(90, RATE, false, List.of(jar), n -> {
            throw new IllegalStateException();
        }));
        assertEquals(12, jar.value);
    }
}
