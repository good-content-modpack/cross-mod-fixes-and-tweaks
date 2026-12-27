package com.goodcontent.crossmodfixes.compat;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraftforge.api.distmarker.Dist;

/** Bundled fallback data must not be published to the provider's common registry. */
final class ClientEntityDataCache<K, V> {
    private final ConcurrentHashMap<K, V> values = new ConcurrentHashMap<>();

    V load(K key, Dist physicalSide, boolean logicalClient, Function<K, V> decode) {
        if (physicalSide != Dist.CLIENT || !logicalClient || key == null) return null;
        return values.computeIfAbsent(key, decode);
    }
}
