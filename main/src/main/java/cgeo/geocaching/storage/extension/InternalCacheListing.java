package cgeo.geocaching.storage.extension;

import cgeo.geocaching.enumerations.CacheType;
import cgeo.geocaching.storage.DataStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.UUID;

import org.apache.commons.lang3.StringUtils;

/**
 * Listing details of a user-defined cache that the cache itself has no field for, kept until the cache is
 * submitted to a geocaching platform. Difficulty, terrain, size, hidden date, short description and hint
 * are stored in the cache's own fields.
 */
public final class InternalCacheListing extends DataStore.DBExtension {

    /*
     * key = geocode of the user-defined cache
     * string1 = id of the intended cache type (CacheType.id), empty if not chosen yet
     * string2 = client id: made once, sent with every submission of this cache, so a repeated
     *           submission (e.g. after a lost answer) never creates a second cache on the platform
     * string3 = log password, empty for none
     */

    private static final DataStore.DBExtensionType TYPE = DataStore.DBExtensionType.DBEXTENSION_INTERNAL_CACHE_LISTING;

    @Nullable public final CacheType intendedType;
    @NonNull public final String clientId;
    @NonNull public final String logPassword;

    private InternalCacheListing(@Nullable final CacheType intendedType, @NonNull final String clientId, @NonNull final String logPassword) {
        this.intendedType = intendedType;
        this.clientId = clientId;
        this.logPassword = logPassword;
    }

    /** The stored details of this cache, or empty ones with a new client id. */
    @NonNull
    public static InternalCacheListing get(@NonNull final String geocode) {
        final DataStore.DBExtension stored = load(TYPE, geocode);
        if (stored == null || StringUtils.isBlank(stored.getString2())) {
            return new InternalCacheListing(null, UUID.randomUUID().toString(), "");
        }
        final String typeId = stored.getString1();
        return new InternalCacheListing(StringUtils.isBlank(typeId) ? null : CacheType.getById(typeId),
                stored.getString2(), StringUtils.defaultString(stored.getString3()));
    }

    /** Stores the details; the client id stays the one this cache got first. */
    public static void set(@NonNull final String geocode, @Nullable final CacheType intendedType, @NonNull final String logPassword) {
        final String clientId = get(geocode).clientId;
        removeAll(TYPE, geocode);
        add(TYPE, geocode, 0, 0, 0, 0, intendedType == null ? "" : intendedType.id, clientId, logPassword, "");
    }

    /** Forgets the details, e.g. when the cache has been submitted or deleted. */
    public static void remove(@NonNull final String geocode) {
        removeAll(TYPE, geocode);
    }
}
