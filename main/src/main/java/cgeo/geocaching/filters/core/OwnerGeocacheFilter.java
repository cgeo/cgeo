package cgeo.geocaching.filters.core;

import cgeo.geocaching.models.Geocache;

import org.apache.commons.lang3.StringUtils;

public class OwnerGeocacheFilter extends StringGeocacheFilter {

    public static OwnerGeocacheFilter create(final String text) {
        return OwnerGeocacheFilter.create(text, false, StringFilter.StringFilterType.CONTAINS);
    }

    public static OwnerGeocacheFilter create(final String text, final boolean matchCase, final StringFilter.StringFilterType filterType) {
        return StringGeocacheFilter.create(GeocacheFilterType.OWNER, text, matchCase, filterType);
    }

    public String getValue(final Geocache cache) {
        final String ownerName = cache.getOwnerDisplayName();
        return StringUtils.isNotBlank(ownerName) ? ownerName : null;
    }

    protected String getSqlColumnName() {
        return "owner";
    }


}
