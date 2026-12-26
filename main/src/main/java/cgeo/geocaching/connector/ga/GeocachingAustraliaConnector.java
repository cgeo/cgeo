package cgeo.geocaching.connector.ga;

import cgeo.geocaching.BuildConfig;
import cgeo.geocaching.connector.AbstractConnector;
import cgeo.geocaching.models.Geocache;

import androidx.annotation.NonNull;

import org.apache.commons.lang3.Strings;

public class GeocachingAustraliaConnector extends AbstractConnector {

    @Override
    @NonNull
    public String getName() {
        return "Geocaching Australia";
    }

    @Override
    @NonNull
    public String getNameAbbreviated() {
        return "GCAU";
    }

    @Override
    @NonNull
    public String getCacheUrl(@NonNull final Geocache cache) {
        return getCacheUrlPrefix() + cache.getGeocode();
    }

    @Override
    @NonNull
    public String getHost() {
        return BuildConfig.HOST_GEOCACHING_AU;
    }

    @Override
    public boolean isOwner(@NonNull final Geocache cache) {
        return false;
    }

    @Override
    public boolean canHandle(@NonNull final String geocode) {
        return (Strings.CI.startsWith(geocode, "GA") || Strings.CI.startsWith(geocode, "TP")) && isNumericId(geocode.substring(2));
    }

    @Override
    @NonNull
    public String[] getGeocodeSqlLikeExpressions() {
        return new String[]{"GA%", "TP%"};
    }

    @Override
    @NonNull
    protected String getCacheUrlPrefix() {
        return getHostUrl() + "/cache/";
    }
}
