package cgeo.geocaching.storage;

import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.storage.DataStore.StorageLocation;

import androidx.annotation.NonNull;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class CacheCacheTest {

    @Test
    public void removeCachesInDatabaseKeepsMemoryOnlyCaches() {
        final CacheCache cacheCache = new CacheCache();
        final Geocache stored = createCache("GC1");
        stored.addStorageLocation(StorageLocation.DATABASE);
        final Geocache memoryOnly = createCache("GC2");
        cacheCache.putCacheInCache(stored);
        cacheCache.putCacheInCache(memoryOnly);

        assertThat(cacheCache.removeCachesInDatabaseFromCache()).isEqualTo(1);

        assertThat(cacheCache.getCacheFromCache("GC1")).isNull();
        assertThat(cacheCache.getCacheFromCache("GC2")).isSameAs(memoryOnly);
        assertThat(cacheCache.removeCachesInDatabaseFromCache()).isEqualTo(0);
    }

    @Test
    public void removeAllAlsoRemovesMemoryOnlyCaches() {
        final CacheCache cacheCache = new CacheCache();
        cacheCache.putCacheInCache(createCache("GC1"));

        cacheCache.removeAllFromCache();

        assertThat(cacheCache.getCacheFromCache("GC1")).isNull();
    }

    @NonNull
    private static Geocache createCache(final String geocode) {
        final Geocache cache = new Geocache();
        cache.setGeocode(geocode);
        return cache;
    }
}
