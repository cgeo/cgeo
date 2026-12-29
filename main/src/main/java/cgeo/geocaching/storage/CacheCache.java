package cgeo.geocaching.storage;

import cgeo.geocaching.location.Viewport;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore.StorageLocation;
import cgeo.geocaching.utils.LeastRecentlyUsedMap;
import cgeo.geocaching.utils.Log;

import androidx.annotation.NonNull;

import java.util.HashSet;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

/**
 * Cache for Caches. Every cache is stored in memory while c:geo is active to
 * speed up the app and to minimize network requests - which are slow.
 */
public class CacheCache {

    /** Absolute lower bound for the cache size, kept for memory constrained devices. */
    private static final int MIN_CACHED_CACHES = 2000;
    /** Absolute upper bound to avoid unbounded growth even on devices with very large heaps. */
    private static final int MAX_CACHED_CACHES_LIMIT = 50000;
    /** Default value */
    public static final int DEFAULT_CACHED_CACHES = 2000;
    /** Actual value in this session */
    public static final int MAX_CACHED_CACHES = calculateMaxCachedCaches();

    private final LeastRecentlyUsedMap<String, Geocache> cachesCache;

    public CacheCache() {
        cachesCache = new LeastRecentlyUsedMap.LruCache<>(MAX_CACHED_CACHES);
    }

    /**
     * Derive the maximum number of caches to keep in memory from the available heap.
     * <br>
     * Take up a quarter of heap at max, assuming 8kB per geocache on average
     */
    private static int calculateMaxCachedCaches() {
        final int cacheSize = Settings.getCacheCacheSize();
        if (cacheSize == 0) {
            // dynamic setting
            final long fromHeap = (Runtime.getRuntime().maxMemory() / 4) / (8L * 1024);
            final int result = (int) Math.max(MIN_CACHED_CACHES, Math.min(MAX_CACHED_CACHES_LIMIT, fromHeap));
            Log.d("CacheCache: max cached caches = " + result + " (maxMemory=" + Runtime.getRuntime().maxMemory() + ")");
            return result;
        } else {
            return Math.max(MIN_CACHED_CACHES, Math.min(MAX_CACHED_CACHES_LIMIT, cacheSize));
        }
    }

    public synchronized void removeAllFromCache() {
        cachesCache.clear();
    }

    /**
     * Removes only those caches which can be reloaded from the database. Caches living solely in memory
     * (e.g. search results or caches of the live map) are kept, as they would be lost otherwise.
     *
     * @return number of removed caches
     */
    public synchronized int removeCachesInDatabaseFromCache() {
        final int sizeBefore = cachesCache.size();
        cachesCache.values().removeIf(Geocache::inDatabase);
        return sizeBefore - cachesCache.size();
    }

    /**
     * @param geocode Geocode of the cache to remove from the cache
     */
    public void removeCacheFromCache(final String geocode) {
        if (StringUtils.isBlank(geocode)) {
            throw new IllegalArgumentException("geocode must not be empty");
        }
        synchronized (this) {
            cachesCache.remove(geocode);
        }
    }

    /**
     * "Store" a cache in the CacheCache. If the cache is already in the CacheCache the cache gets replaced.
     *
     * @param cache Cache
     */
    public void putCacheInCache(final Geocache cache) {
        if (cache == null) {
            throw new IllegalArgumentException("cache must not be null");
        }
        if (StringUtils.isBlank(cache.getGeocode())) {
            throw new IllegalArgumentException("geocode must not be empty");
        }
        synchronized (this) {
            cache.addStorageLocation(StorageLocation.CACHE);
            cachesCache.put(cache.getGeocode(), cache);
        }
    }

    /**
     * @param geocode Geocode of the cache to retrieve from the cache
     * @return cache if found, null else
     */
    public Geocache getCacheFromCache(final String geocode) {
        if (StringUtils.isBlank(geocode)) {
            throw new IllegalArgumentException("geocode must not be empty");
        }
        synchronized (this) {
            return cachesCache.get(geocode);
        }
    }

    public synchronized Set<String> getInViewport(final Viewport viewport) {
        final Set<String> geocodes = new HashSet<>();
        for (final Geocache cache : cachesCache.values()) {
            if (cache.getCoords() == null) {
                // FIXME: this kludge must be removed, it is only present to help us debug the cases where
                // caches contain null coordinates.
                Log.w("CacheCache.getInViewport: got cache with null coordinates: " + cache.getGeocode());
                continue;
            }
            if (viewport.contains(cache)) {
                geocodes.add(cache.getGeocode());
            }
        }
        return geocodes;
    }

    @Override
    @NonNull
    public synchronized String toString() {
        return StringUtils.join(cachesCache.keySet(), ' ');
    }

    public synchronized int getSize() {
        return cachesCache.size();
    }

}
