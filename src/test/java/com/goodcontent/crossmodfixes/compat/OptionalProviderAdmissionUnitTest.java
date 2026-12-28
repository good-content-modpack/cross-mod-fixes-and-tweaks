package com.goodcontent.crossmodfixes.compat;

import com.ferreusveritas.dynamictrees.compat.season.NormalSeasonManager;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OptionalProviderAdmissionUnitTest {
    private static final class UnknownLayout {
        @SuppressWarnings("unused") private final String seasonContextMap = "keep";
    }

    private static final class PlainMapLayout {
        private final Map<String, Integer> seasonContextMap = new HashMap<>(Map.of("kept", 1));
    }

    @Test void dynamicTreesMapOnlyChangesForSupportedEnabledLayout() throws Exception {
        var owner = new PlainMapLayout();
        assertFalse(DynamicTreesSeasonContexts.install(owner, PlainMapLayout.class, false));
        assertInstanceOf(HashMap.class, owner.seasonContextMap);
        assertTrue(DynamicTreesSeasonContexts.install(owner, PlainMapLayout.class, true));
        assertInstanceOf(ConcurrentMap.class, owner.seasonContextMap);
        assertEquals(Map.of("kept", 1), owner.seasonContextMap);
        assertFalse(DynamicTreesSeasonContexts.install(owner, PlainMapLayout.class, true));

        var pinned = new NormalSeasonManager();
        var field = NormalSeasonManager.class.getDeclaredField("seasonContextMap");
        assertTrue(field.trySetAccessible());
        var nativeMap = field.get(pinned);
        assertInstanceOf(ConcurrentMap.class, nativeMap);
        assertFalse(DynamicTreesSeasonContexts.install(pinned, NormalSeasonManager.class, true));
        assertSame(nativeMap, field.get(pinned));
        var unknown = new UnknownLayout();
        assertFalse(DynamicTreesSeasonContexts.install(unknown, UnknownLayout.class, true));
        assertEquals("keep", unknown.seasonContextMap);
        assertFalse(DynamicTreesSeasonContexts.install(new Object(), Object.class, true));
    }

    @Test void withoutScoutNeitherNativeDistanceNorThresholdIsReplaced() {
        assertEquals(5000.5, SaulomonkSpawnDistance.distance(false, 5000.5, () -> fail("Scout data must not be queried")));
        assertEquals(5000.0, SaulomonkSpawnDistance.minimum(false, 5000.0));
        assertEquals(2000.0, SaulomonkSpawnDistance.minimum(true, 5000.0));
        assertEquals(0.0, SaulomonkSpawnDistance.distance(true, 5000.5, () -> 0.0), "onboarding remains fail closed");
        assertEquals(2001.0, SaulomonkSpawnDistance.distance(true, 50.0, () -> 2001.0));
    }
}
