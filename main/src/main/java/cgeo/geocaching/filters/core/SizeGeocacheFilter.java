package cgeo.geocaching.filters.core;

import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.models.Geocache;

import java.util.Arrays;
import java.util.Collection;

public class SizeGeocacheFilter extends ValueGroupGeocacheFilter<CacheSize, CacheSize> {

    public static SizeGeocacheFilter create(final Collection<CacheSize> sizes) {
        return ValueGroupGeocacheFilter.create(GeocacheFilterType.SIZE, sizes);
    }

    public static SizeGeocacheFilter create(final CacheSize... sizes) {
        // Arrays.asList instead of List.of: List.of would throw on null before create(Collection) can reject it with a clear message
        return create(Arrays.asList(sizes));
    }


    @Override
    public CacheSize getRawCacheValue(final Geocache cache) {
        return CacheSize.UNKNOWN.equals(cache.getSize()) ? null : cache.getSize();
    }

    @Override
    public CacheSize valueFromString(final String stringValue) {
        return CacheSize.valueOf(stringValue);
    }

    @Override
    public String valueToUserDisplayableValue(final CacheSize value) {
        return value.getShortName();
    }


    @Override
    public String valueToString(final CacheSize value) {
        return value.name();
    }

    @Override
    public String getSqlColumnName() {
        return "size";
    }

    @Override
    public String valueToSqlValue(final CacheSize value) {
        return value.id;
    }

    @Override
    protected int getMaxUserDisplayItemCount() {
        return 3;
    }
}
