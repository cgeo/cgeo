package cgeo.geocaching.loaders;

import cgeo.geocaching.filters.core.DistanceGeocacheFilter;
import cgeo.geocaching.filters.core.GeocacheFilterType;
import cgeo.geocaching.filters.core.IGeocacheFilter;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.sorting.GeocacheSort;

import android.app.Activity;

import androidx.annotation.NonNull;

public class CoordsGeocacheListLoader extends LiveFilterGeocacheListLoader {
    @NonNull public final Geopoint coords;
    private final boolean applyNearbySearchLimit;

    public CoordsGeocacheListLoader(final Activity activity, final GeocacheSort sort, @NonNull final Geopoint coords, final boolean applyNearbySearchLimit) {
        super(activity, sort);
        this.coords = coords;
        this.applyNearbySearchLimit = applyNearbySearchLimit;
    }

    @Override
    public GeocacheFilterType getFilterType() {
        return GeocacheFilterType.DISTANCE;
    }

    @Override
    public IGeocacheFilter getAdditionalFilterParameter() {
        final int searchLimit = applyNearbySearchLimit ? Settings.getNearbySearchLimit() : Settings.getCoordinateSearchLimit();
        final DistanceGeocacheFilter distanceFilter = searchLimit > 0
                ? DistanceGeocacheFilter.create(0.0f, (float) searchLimit)
                : DistanceGeocacheFilter.create(null, null);
        distanceFilter.setCoordinate(coords);
        return distanceFilter;
    }

}
