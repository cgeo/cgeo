package cgeo.geocaching.connector.oc;

import cgeo.geocaching.BuildConfig;
import cgeo.geocaching.utils.Log;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

public class OCCZConnector extends OCBaseConnector {

    private static final String GEOCODE_PREFIX = "OZ";

    public OCCZConnector() {
        super("OpenCaching.CZ", BuildConfig.HOST_OC_CZ, true, GEOCODE_PREFIX, "OC.CZ");
    }

    @Override
    @Nullable
    public String getGeocodeFromUrl(@NonNull final String url) {
        final Uri uri = Uri.parse(url);
        if (!Strings.CI.contains(uri.getHost(), getShortHost())) {
            return null;
        }

        // host.tld?cacheid=cacheid
        final String id = uri.getQueryParameter("cacheid");
        if (StringUtils.isNotBlank(id)) {
            try {
                final String geocode = GEOCODE_PREFIX + StringUtils.leftPad(Integer.toHexString(Integer.parseInt(id)), 4, '0');
                if (canHandle(geocode)) {
                    return geocode;
                }
            } catch (final NumberFormatException e) {
                Log.e("Unexpected URL for opencaching.cz " + url);
            }
        }
        return super.getGeocodeFromUrl(url);
    }
}
