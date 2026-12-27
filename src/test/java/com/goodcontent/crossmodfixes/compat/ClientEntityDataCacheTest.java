package com.goodcontent.crossmodfixes.compat;

import net.minecraftforge.api.distmarker.Dist;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ClientEntityDataCacheTest {
    @Test void dedicatedBoundaryCanLoadWithoutInitializingClientOrEntityRegistries() {
        assertNull(UntamedClientEntityData.load(null, Dist.DEDICATED_SERVER, true));
        assertNull(UntamedClientEntityData.load(null, Dist.CLIENT, false));
    }

    @Test void integratedServerCannotDecodeOrReadCachedClientFallback() {
        var cache = new ClientEntityDataCache<String, Object>();
        var fallback = new Object();
        assertNull(cache.load("whale", Dist.CLIENT, false, key -> fail("server must not decode")));
        assertSame(fallback, cache.load("whale", Dist.CLIENT, true, key -> fallback));
        assertNull(cache.load("whale", Dist.CLIENT, false, key -> fail("server must not read cached fallback")));
        assertNull(cache.load("whale", Dist.DEDICATED_SERVER, true, key -> fail("dedicated process must veto")));
        assertSame(fallback, cache.load("whale", Dist.CLIENT, true, key -> fail("client translation should be cached")));
    }
}
