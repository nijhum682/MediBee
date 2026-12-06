package com.medibee.webapp.common;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.support.AbstractValueAdaptingCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * In-memory TTL cache manager for read-heavy, slowly changing gateway lookups.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String ACTIVE_DEPARTMENTS = "activeDepartments";
    public static final String PUBLIC_DOCTORS = "publicDoctors";
    public static final String PUBLIC_DOCTOR_PROFILE = "publicDoctorProfile";
    public static final String SCHEDULABLE_DOCTORS = "schedulableDoctors";
    public static final String STAFF_ASSIGNMENT = "staffAssignment";
    public static final String PATIENT_NAME = "patientName";

    private static final Duration DEFAULT_TTL = Duration.ofMinutes(2);
    private static final int MAX_ENTRIES_PER_CACHE = 500;

    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(java.util.List.of(
                new TtlMapCache(ACTIVE_DEPARTMENTS, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE),
                new TtlMapCache(PUBLIC_DOCTORS, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE),
                new TtlMapCache(PUBLIC_DOCTOR_PROFILE, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE),
                new TtlMapCache(SCHEDULABLE_DOCTORS, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE),
                new TtlMapCache(STAFF_ASSIGNMENT, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE),
                new TtlMapCache(PATIENT_NAME, DEFAULT_TTL, MAX_ENTRIES_PER_CACHE)));
        return manager;
    }

    static final class TtlMapCache extends AbstractValueAdaptingCache {

        private record CacheEntry(Object value, long expiresAtMillis) {
            boolean isExpired(long nowMillis) {
                return nowMillis >= expiresAtMillis;
            }
        }

        private final String name;
        private final long ttlMillis;
        private final int maxEntries;
        private final Map<Object, CacheEntry> store = new ConcurrentHashMap<>();

        TtlMapCache(String name, Duration ttl, int maxEntries) {
            super(false);
            this.name = name;
            this.ttlMillis = ttl.toMillis();
            this.maxEntries = maxEntries;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public Object getNativeCache() {
            return store;
        }

        @Override
        protected Object lookup(Object key) {
            CacheEntry entry = store.get(key);
            if (entry == null) {
                return null;
            }
            if (entry.isExpired(System.currentTimeMillis())) {
                store.remove(key, entry);
                return null;
            }
            return entry.value();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(Object key, Callable<T> valueLoader) {
            Object existing = lookup(key);
            if (existing != null) {
                return (T) existing;
            }
            try {
                T loaded = valueLoader.call();
                if (loaded != null) {
                    put(key, loaded);
                }
                return loaded;
            } catch (Exception ex) {
                throw new ValueRetrievalException(key, valueLoader, ex);
            }
        }

        @Override
        public void put(Object key, Object value) {
            if (value == null) {
                return;
            }
            if (store.size() >= maxEntries) {
                evictExpiredEntries();
                if (store.size() >= maxEntries) {
                    store.clear();
                }
            }
            store.put(key, new CacheEntry(value, System.currentTimeMillis() + ttlMillis));
        }

        @Override
        public void evict(Object key) {
            store.remove(key);
        }

        @Override
        public void clear() {
            store.clear();
        }

        private void evictExpiredEntries() {
            long now = System.currentTimeMillis();
            store.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        }
    }
}
