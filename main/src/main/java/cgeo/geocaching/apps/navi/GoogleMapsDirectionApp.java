package cgeo.geocaching.apps.navi;

import cgeo.geocaching.R;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.GeopointFormatter;
import cgeo.geocaching.unifiedmap.googlemaps.GoogleMapsUtils;
import cgeo.geocaching.utils.Log;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

/**
 * Shows the route to a point in Google Maps, using the "directions" action of the Google Maps URLs API.
 * No origin is given, so Google Maps starts at the current device location.
 *
 * @see <a href="https://developers.google.com/maps/documentation/urls/get-started#directions-action">Google Maps URLs: Directions</a>
 */
class GoogleMapsDirectionApp extends AbstractPointNavigationApp {

    private static final String DIRECTIONS_URL = "https://www.google.com/maps/dir/?api=1";

    protected GoogleMapsDirectionApp() {
        super(R.string.cache_menu_maps_directions, null);
    }

    @Override
    public boolean isInstalled() {
        return GoogleMapsUtils.isGoogleMapsInstalled();
    }

    @Override
    public void navigate(@NonNull final Context context, @NonNull final Geopoint coords) {
        try {
            final Uri uri = Uri.parse(DIRECTIONS_URL).buildUpon()
                    .appendQueryParameter("destination", GeopointFormatter.format(GeopointFormatter.Format.LAT_LON_DECDEGREE_COMMA, coords))
                    .build();
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (final Exception e) {
            Log.i("GoogleMapsDirectionApp: application not available.", e);
        }

    }

}
