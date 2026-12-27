package com.goodcontent.crossmodfixes.gametest;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.storage.ServerLevelData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DaylightFixtureWeatherTest {
    @Test void sequentialScenesAndAFailedSceneRestoreEveryOriginalTimerAndFlag() {
        var original = Map.of("DayTime", 3400L, "ClearWeatherTime", 120, "RainTime", 240,
                "ThunderTime", 360, "Raining", true, "Thundering", false);
        var fields = new HashMap<String, Object>(original);
        var data = (ServerLevelData) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ServerLevelData.class}, (instance, method, arguments) -> {
                    String name = method.getName();
                    if (name.startsWith("get")) return fields.get(name.substring(3));
                    if (name.startsWith("is")) return fields.get(name.substring(2));
                    if (name.startsWith("set")) return fields.put(name.substring(3), arguments[0]);
                    throw new AssertionError("Unexpected fixture API call: " + method);
                });
        try (var scope = new DaylightFixtureWeather(data, 6000L)) {
            assertEquals(6000L, data.getDayTime());
            assertFalse(data.isRaining());
            assertEquals(0, data.getClearWeatherTime());
            data.setThunderTime(255);
        }
        assertEquals(original, fields);
        var simulatedFailure = new IllegalStateException("fixture failure");
        assertSame(simulatedFailure, assertThrows(IllegalStateException.class, () -> {
            try (var scope = new DaylightFixtureWeather(data, 18000L)) {
                assertEquals(18000L, data.getDayTime());
                data.setRaining(true);
                throw simulatedFailure;
            }
        }));
        assertEquals(original, fields);
    }
}
