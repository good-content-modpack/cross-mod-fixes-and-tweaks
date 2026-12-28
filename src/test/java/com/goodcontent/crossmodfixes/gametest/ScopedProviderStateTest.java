package com.goodcontent.crossmodfixes.gametest;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScopedProviderStateTest {
    @Test void failedSyntheticWorkCannotConsumeTheLiveQueue() {
        var original = new HashMap<>(Map.of("shared key", 51L, "unrelated", 92L));
        var fixture = new HashMap<>(Map.of("shared key", 3L));
        var neighbor = new HashMap<>(Map.of("neighbor", 123L));
        var data = new HashMap<>(Map.of("level", original, "other", neighbor));
        assertThrows(IllegalArgumentException.class, () -> ScopedProviderState.run(data, "level", original, fixture, () -> {
            assertSame(fixture, data.get("level"));
            data.get("level").remove("shared key");
            assertSame(neighbor, data.get("other"));
            throw new IllegalArgumentException("simulated assertion failure");
        }));
        assertSame(original, data.get("level"));
        assertEquals(Map.of("shared key", 51L, "unrelated", 92L), original);
        assertEquals(Map.of("neighbor", 123L), neighbor);
    }
}
