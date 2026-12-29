package cgeo.geocaching.connector.internal;

import cgeo.geocaching.CacheDetailActivity;
import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.address.AndroidGeocoder;
import cgeo.geocaching.address.OsmNominatumGeocoder;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.connector.capability.CacheCreationCapability;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.enumerations.WaypointType;
import cgeo.geocaching.list.StoredList;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.storage.extension.InternalCacheListing;
import cgeo.geocaching.ui.SimpleItemListModel;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.TextUtils;
import cgeo.geocaching.utils.functions.Action1;
import cgeo.geocaching.utils.html.HtmlUtils;

import android.app.ProgressDialog;
import android.location.Address;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

/**
 * Creates a cache on a platform from a user-defined cache. On success the user-defined cache is replaced by the
 * platform's cache under the code the platform gave it, in the same lists; waypoints the platform did not get
 * (a Final it would show to everyone) are kept as own waypoints. On failure nothing changes on the phone.
 */
public final class InternalCacheSubmit {

    private InternalCacheSubmit() {
        // utility class
    }

    /** Platforms the user can create caches on now. */
    @NonNull
    public static List<CacheCreationCapability> getPlatforms() {
        final List<CacheCreationCapability> result = new ArrayList<>();
        for (final IConnector connector : ConnectorFactory.getConnectors()) {
            if (connector instanceof CacheCreationCapability && ((CacheCreationCapability) connector).canCreateCaches()) {
                result.add((CacheCreationCapability) connector);
            }
        }
        return result;
    }

    /**
     * Asks for the platform and submits the cache. onListingSaved is called when the user fills in missing
     * listing details on the way (the cache is to be saved and its page refreshed, as after the listing dialog).
     */
    public static void start(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final Action1<Geocache> onListingSaved) {
        final List<CacheCreationCapability> platforms = getPlatforms();
        if (platforms.isEmpty()) {
            ActivityMixin.showToast(activity, R.string.internal_cache_submit_no_platform);
            return;
        }
        if (platforms.size() == 1) {
            check(activity, cache, platforms.get(0), onListingSaved);
            return;
        }
        final SimpleDialog.ItemSelectModel<CacheCreationCapability> model = new SimpleDialog.ItemSelectModel<>();
        model.setItems(platforms).setDisplayMapper(p -> TextParam.text(p.getName())).setChoiceMode(SimpleItemListModel.ChoiceMode.SINGLE_PLAIN);
        SimpleDialog.of(activity).setTitle(R.string.internal_cache_submit_choose).selectSingle(model, p -> check(activity, cache, p, onListingSaved));
    }

    /** Opens the listing details while something the platform needs is missing, else asks how to publish. */
    private static void check(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final CacheCreationCapability platform,
                              @NonNull final Action1<Geocache> onListingSaved) {
        final InternalCacheListing listing = InternalCacheListing.get(cache.getGeocode());
        final String missing = missing(cache, listing, platform);
        if (missing != null) {
            SimpleDialog.of(activity).setTitle(R.string.internal_cache_submit_title, platform.getName())
                    .setMessage(TextParam.text(missing))
                    .confirm(() -> InternalCacheListingDialog.show(activity, cache, c -> {
                        onListingSaved.call(c);
                        check(activity, c, platform, onListingSaved);
                    }));
            return;
        }
        final List<Waypoint> withheld = withheldWaypoints(cache, platform);
        final StringBuilder message = new StringBuilder(LocalizationUtils.getString(R.string.internal_cache_submit_publish_question));
        if (!withheld.isEmpty()) {
            message.append("\n\n").append(LocalizationUtils.getPlural(R.plurals.internal_cache_submit_withheld, withheld.size()));
        }
        SimpleDialog.of(activity).setTitle(R.string.internal_cache_submit_title, platform.getName())
                .setMessage(TextParam.text(message))
                .setPositiveButton(TextParam.id(R.string.internal_cache_submit_unpublished))
                .confirm(() -> submit(activity, cache, listing, platform, false), () -> { },
                        () -> submit(activity, cache, listing, platform, true), TextParam.id(R.string.internal_cache_submit_publish_now));
    }

    /** What the platform needs and the listing lacks, as a message; null if nothing is missing. */
    private static String missing(@NonNull final Geocache cache, @NonNull final InternalCacheListing listing, @NonNull final CacheCreationCapability platform) {
        final List<String> missing = new ArrayList<>();
        if (listing.intendedType == null) {
            missing.add(LocalizationUtils.getString(R.string.internal_cache_listing_type));
        } else if (!platform.getCreatableCacheTypes().contains(listing.intendedType)) {
            return LocalizationUtils.getString(R.string.internal_cache_submit_type_not_accepted, listing.intendedType.getL10n(), platform.getName());
        }
        if (cache.getSize() == CacheSize.NOT_CHOSEN || cache.getSize() == CacheSize.UNKNOWN) {
            missing.add(LocalizationUtils.getString(R.string.internal_cache_listing_size));
        }
        if (cache.getDifficulty() <= 0) {
            missing.add(LocalizationUtils.getString(R.string.internal_cache_listing_difficulty));
        }
        if (cache.getTerrain() <= 0) {
            missing.add(LocalizationUtils.getString(R.string.internal_cache_listing_terrain));
        }
        if (cache.getCoords() == null) {
            missing.add(LocalizationUtils.getString(R.string.internal_cache_submit_coordinates));
        }
        return missing.isEmpty() ? null : LocalizationUtils.getString(R.string.internal_cache_submit_missing, StringUtils.join(missing, ", "));
    }

    /** Waypoints not sent: those without coordinates, and Finals the platform would show to everyone. */
    @NonNull
    private static List<Waypoint> withheldWaypoints(@NonNull final Geocache cache, @NonNull final CacheCreationCapability platform) {
        final List<Waypoint> result = new ArrayList<>();
        for (final Waypoint waypoint : cache.getWaypoints()) {
            if (isSent(waypoint, platform.canHideWaypoint(WaypointType.FINAL)) || waypoint.getWaypointType() == WaypointType.ORIGINAL) {
                continue;
            }
            result.add(waypoint);
        }
        return result;
    }

    /** Whether a waypoint goes to the platform: one with coordinates, made by the owner, and a Final only where the platform can hide it. */
    static boolean isSent(@NonNull final Waypoint waypoint, final boolean platformHidesFinal) {
        final WaypointType type = waypoint.getWaypointType();
        return waypoint.getCoords() != null && type != WaypointType.ORIGINAL && type != WaypointType.GENERATED
                && (type != WaypointType.FINAL || platformHidesFinal);
    }

    @SuppressWarnings("deprecation") // ProgressDialog, as elsewhere in c:geo
    private static void submit(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final InternalCacheListing listing,
                               @NonNull final CacheCreationCapability platform, final boolean publishNow) {
        final ProgressDialog progress = ProgressDialog.show(activity, LocalizationUtils.getString(R.string.internal_cache_submit_title, platform.getName()),
                LocalizationUtils.getString(R.string.internal_cache_submit_progress), true, false);
        AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler, () -> createAndSwitch(cache, listing, platform, publishNow), result -> {
            progress.dismiss();
            if (!result.isCreated()) {
                SimpleDialog.of(activity).setTitle(R.string.internal_cache_submit_title, platform.getName())
                        .setMessage(R.string.internal_cache_submit_failed, result.error).show();
                return;
            }
            ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.internal_cache_submit_done, result.geocode));
            CacheDetailActivity.startActivity(activity, result.geocode);
            activity.finish();
        });
    }

    /**
     * Creates the cache on the platform, then turns the user-defined cache into it: the stored cache gets the platform's
     * geocode with everything stored for it (lists, personal note, variables, waypoints, route, images), the waypoints now
     * on the platform are removed locally (the refresh brings the platform's), and the cache is refreshed from the platform.
     * If the switch fails, the user-defined cache stays: a new submission returns the same cache (client id).
     */
    @WorkerThread
    @NonNull
    private static CacheCreationCapability.Result createAndSwitch(@NonNull final Geocache cache, @NonNull final InternalCacheListing listing,
                                                                  @NonNull final CacheCreationCapability platform, final boolean publishNow) {
        final List<CacheCreationCapability.ListingWaypoint> waypoints = new ArrayList<>();
        for (final Waypoint waypoint : cache.getWaypoints()) {
            if (isSent(waypoint, platform.canHideWaypoint(WaypointType.FINAL))) {
                waypoints.add(new CacheCreationCapability.ListingWaypoint(waypoint.getWaypointType(), waypoint.getCoords(), waypointText(waypoint)));
            }
        }
        final Date hidden = cache.getHiddenDate() != null ? cache.getHiddenDate() : new Date();
        final CacheCreationCapability.Result result = platform.createCache(new CacheCreationCapability.Listing(
                listing.clientId, StringUtils.trim(cache.getName()), listing.intendedType, cache.getSize(), cache.getDifficulty(), cache.getTerrain(),
                cache.getCoords(), countryCode(cache.getCoords()), hidden, plain(cache.getShortDescription()), description(cache), StringUtils.trim(StringUtils.defaultString(cache.getHint())),
                listing.logPassword, waypoints, publishNow));
        if (!result.isCreated()) {
            return result;
        }

        // a copy of the platform's cache stored earlier (e.g. opened after an answer got lost) gives way, unless it is in a list
        final Geocache stored = DataStore.loadCache(result.geocode, LoadFlags.LOAD_ALL_DB_ONLY);
        if (stored != null) {
            if (!stored.getLists().isEmpty()) {
                return CacheCreationCapability.Result.refused(LocalizationUtils.getString(R.string.internal_cache_submit_already_stored, result.geocode));
            }
            DataStore.removeCache(result.geocode, LoadFlags.REMOVE_ALL);
        }
        final Set<Integer> lists = new HashSet<>();
        for (final Integer listId : cache.getLists()) {
            if (listId >= StoredList.STANDARD_LIST_ID) {
                lists.add(listId);
            }
        }
        if (!DataStore.renameCache(cache.getGeocode(), result.geocode)) {
            return CacheCreationCapability.Result.refused(LocalizationUtils.getString(R.string.internal_cache_submit_not_switched, result.geocode));
        }
        final boolean platformHidesFinal = platform.canHideWaypoint(WaypointType.FINAL);
        for (final Waypoint waypoint : cache.getWaypoints()) {
            if (isSent(waypoint, platformHidesFinal)) {
                DataStore.deleteWaypoint(waypoint.getId());
            }
        }
        if (lists.isEmpty()) {
            lists.add(StoredList.STANDARD_LIST_ID);
        }
        if (!Geocache.storeCache(null, result.geocode, lists, true, null)) {
            // the cache has its new code with all local data; a later refresh loads the platform's data
            Log.w("InternalCacheSubmit: " + result.geocode + " created and switched, but not refreshed");
        }
        return result;
    }

    /** The country the coordinates lie in, as c:geo finds addresses (Android's geocoder, else OSM Nominatim); empty if unknown. */
    @WorkerThread
    @NonNull
    private static String countryCode(@NonNull final Geopoint coords) {
        try {
            final Address address = new AndroidGeocoder(CgeoApplication.getInstance()).getFromLocation(coords)
                    .onErrorResumeNext(throwable -> OsmNominatumGeocoder.getFromLocation(coords)).blockingGet();
            return StringUtils.upperCase(StringUtils.defaultString(address.getCountryCode()), Locale.ROOT);
        } catch (final RuntimeException e) {
            Log.w("InternalCacheSubmit: no country for " + coords, e);
            return "";
        }
    }

    @NonNull
    private static String waypointText(@NonNull final Waypoint waypoint) {
        return StringUtils.trim(StringUtils.join(new String[] {waypoint.getName(), plain(waypoint.getNote()), plain(waypoint.getUserNote())}, "\n").replaceAll("\n+", "\n"));
    }

    /** The description as plain text; c:geo's placeholder text of a new user-defined cache is not sent. */
    @NonNull
    private static String description(@NonNull final Geocache cache) {
        final String text = plain(cache.getDescription());
        return text.equals(LocalizationUtils.getString(R.string.internal_cache_default_description)) ? "" : text;
    }

    /** The text as plain text: HTML converted, plain text (e.g. typed in c:geo) kept with its line breaks. */
    @NonNull
    static String plain(final String text) {
        final String value = StringUtils.defaultString(text);
        return StringUtils.trim(TextUtils.containsHtml(value) ? HtmlUtils.extractText(value) : value);
    }
}
