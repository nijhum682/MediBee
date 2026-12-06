package com.medibee.webapp.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CacheConfigTests {

    @Test
    void ttlMapCacheHitsUntilExpiredAndSupportsEviction() throws InterruptedException {
        CacheConfig.TtlMapCache cache = new CacheConfig.TtlMapCache("test", Duration.ofMillis(60), 10);
        AtomicInteger loads = new AtomicInteger();

        String first = cache.get("k1", () -> "v" + loads.incrementAndGet());
        String second = cache.get("k1", () -> "v" + loads.incrementAndGet());

        assertEquals("v1", first);
        assertEquals("v1", second);
        assertEquals(1, loads.get());

        cache.evict("k1");
        assertNull(cache.get("k1"));

        String third = cache.get("k1", () -> "v" + loads.incrementAndGet());
        assertEquals("v2", third);

        Thread.sleep(80);
        assertNull(cache.get("k1"));
    }
}
