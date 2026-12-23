package cgeo.geocaching.connector.capability;

import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.enumerations.CacheType;
import cgeo.geocaching.enumerations.WaypointType;
import cgeo.geocaching.location.Geopoint;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * A platform on which the user can create a geocache from c:geo (from a user-defined cache).
 */
public interface CacheCreationCapability extends IConnector {

    /** Whether the logged-in user can create caches there now (installation supports it, user logged in). */
    boolean canCreateCaches();

    /** The cache types this platform accepts. */
    @NonNull
    Set<CacheType> getCreatableCacheTypes();

    /**
     * Whether a waypoint of this type is shown only to the owner and to players who are meant to see it.
     * Where it isn't (e.g. a Final on a platform that shows every waypoint to everyone), it is not sent.
     */
    boolean canHideWaypoint(@NonNull WaypointType type);

    /** Creates the cache; on success the result holds its code on this platform. */
    @WorkerThread
    @NonNull
    Result createCache(@NonNull Listing listing);

    /** Everything a platform gets for a new cache. */
    final class Listing {
        @NonNull public final String clientId;
        @NonNull public final String name;
        @NonNull public final CacheType type;
        @NonNull public final CacheSize size;
        public final float difficulty;
        public final float terrain;
        @NonNull public final Geopoint coords;
        /** two-letter code of the country the cache lies in, empty if unknown */
        @NonNull public final String countryCode;
        @NonNull public final Date hidden;
        @NonNull public final String shortDescription;
        @NonNull public final String description;
        @NonNull public final String hint;
        @NonNull public final String logPassword;
        @NonNull public final List<ListingWaypoint> waypoints;
        public final boolean publishNow;

        @SuppressWarnings("PMD.ExcessiveParameterList")
        public Listing(@NonNull final String clientId, @NonNull final String name, @NonNull final CacheType type, @NonNull final CacheSize size,
                       final float difficulty, final float terrain, @NonNull final Geopoint coords, @NonNull final String countryCode, @NonNull final Date hidden,
                       @NonNull final String shortDescription, @NonNull final String description, @NonNull final String hint,
                       @NonNull final String logPassword, @NonNull final List<ListingWaypoint> waypoints, final boolean publishNow) {
            this.clientId = clientId;
            this.name = name;
            this.type = type;
            this.size = size;
            this.difficulty = difficulty;
            this.terrain = terrain;
            this.coords = coords;
            this.countryCode = countryCode;
            this.hidden = hidden;
            this.shortDescription = shortDescription;
            this.description = description;
            this.hint = hint;
            this.logPassword = logPassword;
            this.waypoints = Collections.unmodifiableList(waypoints);
            this.publishNow = publishNow;
        }
    }

    /** An additional waypoint of a new cache. */
    final class ListingWaypoint {
        @NonNull public final WaypointType type;
        @NonNull public final Geopoint coords;
        @NonNull public final String description;

        public ListingWaypoint(@NonNull final WaypointType type, @NonNull final Geopoint coords, @NonNull final String description) {
            this.type = type;
            this.coords = coords;
            this.description = description;
        }
    }

    /** Code of the created cache, or the platform's reason for refusing it. */
    final class Result {
        @Nullable public final String geocode;
        @NonNull public final String error;

        private Result(@Nullable final String geocode, @NonNull final String error) {
            this.geocode = geocode;
            this.error = error;
        }

        @NonNull
        public static Result created(@NonNull final String geocode) {
            return new Result(geocode, "");
        }

        @NonNull
        public static Result refused(@NonNull final String error) {
            return new Result(null, error);
        }

        public boolean isCreated() {
            return geocode != null;
        }
    }
}
