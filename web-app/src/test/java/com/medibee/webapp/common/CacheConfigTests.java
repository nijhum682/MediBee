package com.medibee.webapp.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.SimpleCacheManager;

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

    @Test
    void ttlMapCacheIgnoresNullValuesAndSupportsClear() {
        CacheConfig.TtlMapCache cache = new CacheConfig.TtlMapCache("test", Duration.ofSeconds(10), 10);
        cache.put("nullKey", null);
        assertNull(cache.get("nullKey"));

        cache.put("k1", "v1");
        cache.put("k2", "v2");
        assertEquals("v1", cache.get("k1", String.class));

        cache.clear();
        assertNull(cache.get("k1"));
        assertNull(cache.get("k2"));
    }

    @Test
    void ttlMapCacheEvictsWhenMaxEntriesReached() {
        CacheConfig.TtlMapCache cache = new CacheConfig.TtlMapCache("bounded", Duration.ofSeconds(10), 2);
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");

        assertEquals("3", cache.get("c", String.class));
        assertNull(cache.get("a"));
    }

    @Test
    void cacheConfigRegistersAllNamedCaches() {
        SimpleCacheManager manager = (SimpleCacheManager) new CacheConfig().cacheManager();
        manager.afterPropertiesSet();
        assertNotNull(manager.getCache(CacheConfig.ACTIVE_DEPARTMENTS));
        assertNotNull(manager.getCache(CacheConfig.PUBLIC_DOCTORS));
        assertNotNull(manager.getCache(CacheConfig.PUBLIC_DOCTOR_PROFILE));
        assertNotNull(manager.getCache(CacheConfig.SCHEDULABLE_DOCTORS));
        assertNotNull(manager.getCache(CacheConfig.STAFF_ASSIGNMENT));
        assertNotNull(manager.getCache(CacheConfig.PATIENT_NAME));
    }
}
