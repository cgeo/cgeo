package cgeo.geocaching.utils;

import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.R;
import cgeo.geocaching.enumerations.CacheListType;
import cgeo.geocaching.enumerations.CacheType;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.enumerations.WaypointType;
import cgeo.geocaching.filters.NamedFilter;
import cgeo.geocaching.list.StoredList;
import cgeo.geocaching.log.LogEntry;
import cgeo.geocaching.log.LogType;
import cgeo.geocaching.log.ReportProblemType;
import cgeo.geocaching.maps.CacheMarker;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.INamedGeoCoordinate;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.models.geoitem.GeoIcon;
import cgeo.geocaching.models.geoitem.GeoPrimitive;
import cgeo.geocaching.service.CacheDownloaderService;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.unifiedmap.LayerHelper;
import cgeo.geocaching.unifiedmap.geoitemlayer.GeoItemLayer;
import static cgeo.geocaching.utils.DisplayUtils.SIZE_CACHE_MARKER_DP;
import static cgeo.geocaching.utils.DisplayUtils.SIZE_LIST_MARKER_DP;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.Pair;
import android.util.SparseArray;
import android.view.Gravity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.builder.HashCodeBuilder;

public final class MapMarkerUtils {

    public static final int FAILING_MARKER = -1834520755;
    public static final int TRIGGERING_MARKER = -1890745585;
    public static final AtomicInteger ID_GIVER = new AtomicInteger(1);

    private static final String CACHE_WAYPOINT_HIGHLIGHTER_BACKGROUND = "cacheWaypointHighlighterBackground";
    private static final String CACHE_WAYPOINT_HIGHLIGHTER_GEOITEM = "cacheWaypointHighlighterGeoitem";

    private static final int MAX_MARKERS = 2;

    private static final Map<Integer, String> list2marker = new TreeMap<>();
    private static Boolean listsRead = false;

    // Marker options and their dependent caches are refreshed together in resetAllCaches().
    private static final SparseArray<CacheMarker> overlaysCache = new SparseArray<>();
    // Submarkers are composed as drawables; they never need an intermediate bitmap.
    private static final SparseArray<Drawable> badgeCache = new SparseArray<>();
    private static final Map<String, EmojiUtils.EmojiPaint> emojiPaintMap = new HashMap<>();
    private static float scalingFactorCacheIcons;
    private static float scalingFactorWpIcons;
    private static volatile boolean dtMarkerEnabled;

    static {
        resetAllCaches();
    }

    private MapMarkerUtils() {
        // Do not instantiate
    }

    /**
     * Clear all caches and reload marker appearance options.
     */
    public static synchronized void resetAllCaches() {
        synchronized (overlaysCache) {
            overlaysCache.clear();
            badgeCache.clear();
            emojiPaintMap.clear();
            scalingFactorCacheIcons = Settings.getInt(R.string.pref_mapCacheScaling, 100) / 100.0f;
            scalingFactorWpIcons = Settings.getInt(R.string.pref_mapWpScaling, 100) / 100.0f;
            dtMarkerEnabled = Settings.isDTMarkerEnabled();
        }
    }

    /**
     * Clear the cache of drawable items.
     */
    public static void clearCachedItems() {
        synchronized (overlaysCache) {
            overlaysCache.clear();
            badgeCache.clear();
        }
    }

    /**
     * Obtain the drawable for a given cache.
     * Return a drawable from the cache, if a similar drawable was already generated.
     * <br>
     * cacheListType should be Null if the requesting activity is Map.
     * <br>
     * @param res           the resources to use
     * @param cache         the cache to build the drawable for
     * @param cacheListType the current CacheListType or Null
     * @return a drawable representing the current cache status
     */
    @NonNull
    public static CacheMarker getCacheMarker(final Resources res, final Geocache cache, @Nullable final CacheListType cacheListType, final boolean applyScaling) {
        final List<String> assignedMarkers = getAssignedMarkers(cache);
        final Integer loggedMarkerId = getMarkerIdIfLogged(cache);
        final int hashcode = new HashCodeBuilder()
                .append(cache.getAssignedEmoji()) // center
                .append(cache.getType().id)
                .append(cache.isDisabled())
                .append(cache.isArchived())
                .append(cache.getMapMarkerId())
                .append(loggedMarkerId) // top left
                .append(cache.hasUserModifiedCoords()) // bottom right
                .append(cache.hasFinalDefined())
                .append(cache.getPersonalNote() != null) // bottom left
                .append(dtMarkerEnabled ? cache.getTerrain() : false) // top right
                .append(dtMarkerEnabled ? cache.getDifficulty() : false)
                .append(showFloppyOverlay(cacheListType)) // top center/right
                .append(CacheDownloaderService.isDownloadPending(cache))
                .append(showPin(cacheListType)) // map vs others
                .append(cache.getLists().isEmpty()) // left/right
                .append(assignedMarkers)
                .append(applyScaling) // global
                .toHashCode();


        synchronized (overlaysCache) {
            CacheMarker marker = overlaysCache.get(hashcode);
            if (marker == null) {
                final int id = ID_GIVER.incrementAndGet();
                final Drawable dr = createCacheMarker(res, cache, cacheListType, assignedMarkers, applyScaling, loggedMarkerId);
                marker = new CacheMarker(hashcode, id, dr);
                overlaysCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Build the drawable for a given cache, scaling only after assembling all layers.
     *
     * @param res           the resources to use
     * @param cache         the cache to build the drawable for
     * @param cacheListType the current CacheListType or Null
     * @return a drawable representing the current cache status
     */
    @NonNull
    static Drawable createCacheMarker(final Resources res, final Geocache cache, @Nullable final CacheListType cacheListType, final List<String> assignedMarkers, final boolean applyScaling) {
        return createCacheMarker(res, cache, cacheListType, assignedMarkers, applyScaling, getMarkerIdIfLogged(cache));
    }

    @NonNull
    // method readability will not improve by splitting it up
    @SuppressWarnings("PMD.NPathComplexity")
    private static Drawable createCacheMarker(final Resources res, final Geocache cache, @Nullable final CacheListType cacheListType, final List<String> assignedMarkers, final boolean applyScaling, @Nullable final Integer loggedMarkerId) {
        final String useEmoji = cache.getAssignedEmoji();
        final float scaling = getCacheScalingFactor(applyScaling);
        final boolean bigSmileys = showBigSmileys(cacheListType);

        // marker shape
        final Drawable marker = ResourcesCompat.getDrawable(res, cache.getMapMarkerId(), null);
        final CompositeDrawable.Builder builder = new CompositeDrawable.Builder();
        if (showPin(cacheListType)) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_pin, true));
        }
        builder.addOwned(marker);

        // marker foreground
        final int mainMarkerId = getMainMarkerId(cache, bigSmileys, loggedMarkerId);
        final boolean mainIconIsTypeIcon = mainMarkerId == cache.getType().iconId;

        // Main icon
        if (bigSmileys && !mainIconIsTypeIcon) {
            // log icon in bigSmiley mode
            builder.addOwned(ViewUtils.getDrawable(mainMarkerId, true), Gravity.CENTER, DisplayUtils.getPxFromDp(res, SIZE_CACHE_MARKER_DP, 1.0f), DisplayUtils.getPxFromDp(res, SIZE_CACHE_MARKER_DP, 1.0f));
        } else if (StringUtils.isNotBlank(cache.getAssignedEmoji())) {
            // custom icon
            builder.addOwned(getEmojiDrawable(res, useEmoji, "mainIconForCache", scaling));
        } else {
            // type icon
            // cache type background color
            final int tintColor = (cache.isArchived() || cache.isDisabled()) ? R.color.cacheType_disabled : cache.getType().typeColor;
            // make drawable mutatable, as setting tint will otherwise change the background for all markers (on Android 7-9)!
            final Drawable backgroundTemp = ViewUtils.getDrawable(cache.getMapMarkerBackgroundId(), true);
            DrawableCompat.setTint(backgroundTemp, ResourcesCompat.getColor(res, tintColor, null));
            builder.addOwned(backgroundTemp);
            // main icon (type icon / custom cache icon)
            builder.addOwned(ViewUtils.getDrawable(mainMarkerId, true));
        }

        // overlays
        // center: archived
        if (cache.isArchived()) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.type_overlay_archived, true));
        }
        // top-right: DT marker / sync / stored
        if (dtMarkerEnabled) {
            builder.add(getDTRatingMarker(res, cache.supportsDifficultyTerrain(), cache.getDifficulty(), cache.getTerrain()), Gravity.TOP | Gravity.RIGHT);
        } else if (CacheDownloaderService.isDownloadPending(cache)) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_storing, true), Gravity.TOP | Gravity.RIGHT);
        } else if (!cache.getLists().isEmpty() && showFloppyOverlay(cacheListType)) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_stored, true), Gravity.TOP | Gravity.RIGHT);
        }
        // top-center: sync / stored (if DT marker enabled)
        if (dtMarkerEnabled && CacheDownloaderService.isDownloadPending(cache)) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_storing, true), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        } else if (dtMarkerEnabled && !cache.getLists().isEmpty() && showFloppyOverlay(cacheListType)) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_stored, true), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        }
        // top-left: will attend / found / not found / offline-logs - if not logged and custom emoji assigned or bigSmileyMode - show icon
        if (!bigSmileys) {
            if (loggedMarkerId != null) {
                builder.addOwned(ViewUtils.getDrawable(loggedMarkerId, true), Gravity.TOP | Gravity.LEFT);
            } else if (StringUtils.isNotBlank(cache.getAssignedEmoji())) {
                builder.add(getTypeMarker(res, cache, true, false, true), Gravity.TOP | Gravity.LEFT);
            }
        } else if (!mainIconIsTypeIcon || StringUtils.isNotBlank(cache.getAssignedEmoji())) {
            builder.add(getTypeMarker(res, cache, true, false, true), Gravity.TOP | Gravity.LEFT);
        }

        // bottom-right: user modified coords / final waypoint defined
        if (cache.hasUserModifiedCoords() && mainMarkerId != R.drawable.marker_usermodifiedcoords) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_usermodifiedcoords, true), Gravity.BOTTOM | Gravity.RIGHT);
        } else if (cache.hasFinalDefined() && !cache.hasUserModifiedCoords()) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_hasfinal, true), Gravity.BOTTOM | Gravity.RIGHT);
        }
        // bottom-left: personal note
        if (cache.getPersonalNote() != null) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_personalnote, true), Gravity.BOTTOM | Gravity.LEFT);
        }

        // center-left/center-right: list markers
        addListMarkers(res, builder, assignedMarkers, true, scaling);

        return builder.build(scaling);
    }

    /**
     * Obtain the drawable for a given waypoint.
     * Return a drawable from the cache, if a similar drawable was already generated.
     *
     * @param res      the resources to use
     * @param waypoint the waypoint to build the drawable for
     * @return a drawable representing the current waypoint status
     */
    @NonNull
    public static CacheMarker getWaypointMarker(final Resources res, final Waypoint waypoint, final boolean showPin, final boolean applyScaling) {
        final WaypointType waypointType = waypoint.getWaypointType();
        final String id = null == waypointType ? WaypointType.WAYPOINT.id : waypointType.id;

        final HashCodeBuilder hcb = new HashCodeBuilder()
                .append(waypoint.isVisited())
                .append(id)
                .append(waypoint.getMapMarkerId())
                .append(waypoint.getAssignedEmoji())
                .append(showPin)
                .append(applyScaling);
        final Geocache cache = waypoint.getParentGeocache();
        final List<String> assignedMarkers = cache == null ? Collections.emptyList() : getAssignedMarkers(cache);
        final Integer loggedMarkerId = cache == null ? null : getMarkerIdIfLogged(cache);
        if (null != cache) {
            hcb.append(assignedMarkers)
                    .append(loggedMarkerId)
                    .append(cache.isDisabled())
                    .append(cache.isArchived())
                    .append(cache.isLinearAlc() ? waypoint.getPrefix() : false)
                    .append(cache.getAssignedEmoji())
                    .append(cache.getType())
                    .append(cache.isFound());
        }
        final int hashcode = hcb.toHashCode();

        synchronized (overlaysCache) {
            CacheMarker marker = overlaysCache.get(hashcode);
            if (marker == null) {
                marker = new CacheMarker(hashcode, createWaypointMarker(res, waypoint, cache, assignedMarkers, showPin, applyScaling, loggedMarkerId));
                overlaysCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Build the drawable for a given waypoint.
     *
     * @param res      the resources to use
     * @param waypoint the waypoint to build the drawable for
     * @return a drawable representing the current waypoint status
     */
    @NonNull
    // method readability will not improve by splitting it up
    @SuppressWarnings("PMD.NPathComplexity")
    private static Drawable createWaypointMarker(final Resources res, final Waypoint waypoint, @Nullable final Geocache cache, final List<String> assignedMarkers, final boolean forMap, final boolean applyScaling, @Nullable final Integer loggedMarkerId) {
        final WaypointType waypointType = waypoint.getWaypointType();
        final float scaling = getWaypointScalingFactor(applyScaling);

        final Drawable marker = ResourcesCompat.getDrawable(res, waypoint.getMapMarkerId(), null);

        final CompositeDrawable.Builder builder = new CompositeDrawable.Builder();
        if (forMap) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_pin, true));
        }
        builder.addOwned(marker);

        int stagenum = 0;
        if (cache != null && cache.isLinearAlc()) {
            try {
                stagenum = Integer.parseInt(waypoint.getPrefix());
            } catch (NumberFormatException ignore) {
                // do nothing
            }
        }
        final Drawable waypointTypeIcon;
        if (!StringUtils.isBlank(waypoint.getAssignedEmoji())) {
            final int size = DisplayUtils.getPxFromDp(res, 19f, 1);
            waypointTypeIcon = withLogicalEmojiSize(EmojiUtils.getEmojiDrawable(Math.max(1, (int) Math.ceil(size * scaling)), waypoint.getAssignedEmoji()), size);
        } else if (stagenum > 0) {
            waypointTypeIcon = getStageNumberMarker(res, stagenum);
        } else {
            // make drawable mutatable before setting a tint, as otherwise it will change the background for all markers (on Android 7-9)!
            waypointTypeIcon = ViewUtils.getDrawable(waypointType.markerId, true);
            if (cache != null && (cache.isDisabled() || cache.isArchived())) {
                DrawableCompat.setTint(waypointTypeIcon, ResourcesCompat.getColor(res, R.color.cacheType_disabled, null));
            }
        }
        builder.addOwned(waypointTypeIcon);

        if (cache != null && cache.isArchived()) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.type_overlay_archived, true));
        }
        // bottom-right: visited
        if (waypoint.isVisited()) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_visited, true), Gravity.BOTTOM | Gravity.RIGHT);
        }

        // top-left: emoji
        if (cache != null) {
            if (forMap && loggedMarkerId != null) {
                builder.addOwned(ViewUtils.getDrawable(loggedMarkerId, true), Gravity.TOP | Gravity.LEFT);
            } else if (forMap && StringUtils.isNotBlank(cache.getAssignedEmoji())) {
                builder.addOwned(getEmojiMarker(res, cache.getAssignedEmoji(), scaling), Gravity.TOP | Gravity.LEFT);
            } else if (forMap) {
                builder.add(getTypeMarker(res, cache, true, false, false), Gravity.TOP | Gravity.LEFT);
            }
            addListMarkers(res, builder, assignedMarkers, false, scaling);
        }
        final CompositeDrawable markerDrawable = builder.build(scaling);
        if ((waypoint.isVisited() || (cache != null && cache.isFound())) && Settings.getVisitedWaypointsSemiTransparent()) {
            markerDrawable.setAlpha(144);
        }
        return markerDrawable;
    }

    /**
     * Obtain the drawable for a given cache.
     * Return a drawable from the cache, if a similar drawable was already generated.
     * <br>
     * cacheListType should be Null if the requesting activity is Map.
     *
     * @param res   the resources to use
     * @param cache the cache to build the drawable for
     * @return a drawable representing the current cache status
     */
    @NonNull
    public static CacheMarker getCacheDotMarker(final Resources res, final Geocache cache) {
        final int hashcode = new HashCodeBuilder()
                .append(cache.getType().typeColor)
                .append(cache.getMapDotMarkerId())
                .append(cache.isFound())
                .append(cache.isDisabled())
                .append(cache.isArchived())
                .append(cache.hasLogOffline())
                .append(cache.getOfflineLogType())
                .append(getOfflineLogReportProblem(cache))
                .append(cache.hasUserModifiedCoords())
                .append(cache.hasFinalDefined())
                .toHashCode();

        synchronized (overlaysCache) {
            CacheMarker marker = overlaysCache.get(hashcode);
            if (marker == null) {
                marker = new CacheMarker(hashcode, createCacheDotMarker(res, cache));
                overlaysCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Build the drawable for a given cache.
     *
     * @param res   the resources to use
     * @param cache the cache to build the drawable for
     * @return a drawable representing the current cache status
     */
    @NonNull
    private static Drawable createCacheDotMarker(final Resources res, final Geocache cache) {
        int dotIcon = -1;
        int tintColor;

        // Background color: Cache type color / disabled
        tintColor = cache.getType().typeColor;
        if (cache.isArchived() || cache.isDisabled()) {
            tintColor = R.color.cacheType_disabled;
        }

        // Overlay icon: 1. Found, 2. Offline Log, 3. Modified Coordinates, 4. Has Final Waypoint
        if (cache.isFound()) {
            dotIcon = R.drawable.dot_found;
            tintColor = R.color.dotBg_found;
        } else if (cache.hasLogOffline()) {
            final LogEntry offlineLog = cache.getOfflineLog();
            // logs of type NOTE may have a NA/NM log attached to them
            if (offlineLog.logType.isFoundLog()) {
                dotIcon = R.drawable.dot_found;
                tintColor = R.color.dotBg_foundOffline;
            } else if (offlineLog.logType == LogType.DIDNT_FIND_IT) {
                dotIcon = R.drawable.dot_not_found_offline;
                tintColor = R.color.dotBg_notFound;
            } else if (cache.hasWillAttendForFutureEvent()) {
                dotIcon = R.drawable.dot_marker_calendar;
                tintColor = R.color.dotBg_calendar;
            } else if (offlineLog.logType == LogType.NOTE) {
                if (offlineLog.reportProblem == ReportProblemType.NO_PROBLEM) {
                    dotIcon = R.drawable.dot_note_offline;
                    tintColor = R.color.dotBg_offlineLogNote;
                } else if (offlineLog.reportProblem == ReportProblemType.ARCHIVE) {
                    dotIcon = R.drawable.dot_marker_archive_offline;
                    tintColor = R.color.dotBg_offlineLogArchive;
                } else {
                    dotIcon = R.drawable.dot_marker_maintenance_offline;
                    tintColor = R.color.dotBg_offlineLogMaintanance;
                }
            }
        } else if (cache.hasUserModifiedCoords()) {
            dotIcon = R.drawable.dot_marker_usermodifiedcoords;
        } else if (cache.hasFinalDefined()) {
            dotIcon = R.drawable.dot_marker_hasfinal;
        }

        final Drawable dotMarker = ResourcesCompat.getDrawable(res, cache.getMapDotMarkerId(), null);
        // make drawable mutatable, as setting tint will otherwise change the background for all markers (on Android 7-9)!
        final Drawable dotBackground = ViewUtils.getDrawable(cache.getMapDotMarkerBackgroundId(), true);
        DrawableCompat.setTint(dotBackground, ResourcesCompat.getColor(res, tintColor, null));

        final CompositeDrawable.Builder builder = new CompositeDrawable.Builder();
        builder.addOwned(dotMarker);
        builder.addOwned(dotBackground);
        if (dotIcon != -1) {
            builder.addOwned(ViewUtils.getDrawable(dotIcon, true));
        }
        return builder.build();
    }

    /**
     * Obtain the drawable for a given waypoint.
     * Return a drawable from the cache, if a similar drawable was already generated.
     *
     * @param res      the resources to use
     * @param waypoint the waypoint to build the drawable for
     * @return a drawable representing the current waypoint status
     */
    @NonNull
    public static CacheMarker getWaypointDotMarker(final Resources res, final Waypoint waypoint) {
        boolean cacheIsDisabled = false;
        boolean cacheIsArchived = false;
        final String geocode = waypoint.getGeocode();
        if (StringUtils.isNotBlank(geocode)) {
            final Geocache cache = DataStore.loadCache(geocode, LoadFlags.LOAD_CACHE_OR_DB);
            if (null != cache) {
                cacheIsDisabled = cache.isDisabled();
                cacheIsArchived = cache.isArchived();
            }
        }
        final int hashcode = new HashCodeBuilder()
                .append(waypoint.getMapDotMarkerId())
                .append(waypoint.getWaypointType())
                .append(cacheIsDisabled)
                .append(cacheIsArchived)
                .toHashCode();

        synchronized (overlaysCache) {
            CacheMarker marker = overlaysCache.get(hashcode);
            if (marker == null) {
                marker = new CacheMarker(hashcode, createWaypointDotMarker(res, waypoint));
                overlaysCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Build the drawable for a given waypoint.
     *
     * @param res      the resources to use
     * @param waypoint the waypoint to build the drawable for
     * @return a drawable representing the current waypoint status
     */
    @NonNull
    private static Drawable createWaypointDotMarker(final Resources res, final Waypoint waypoint) {
        final Drawable dotMarker = ViewUtils.getDrawable(waypoint.getMapDotMarkerId(), true);
        DrawableCompat.setTint(dotMarker, ResourcesCompat.getColor(res, R.color.dotBg_waypointOutline, null));
        final Drawable dotBackground = ViewUtils.getDrawable(waypoint.getMapDotMarkerBackgroundId(), true);
        DrawableCompat.setTint(dotBackground, ResourcesCompat.getColor(res, R.color.dotBg_waypointBg, null));

        final Drawable dotIcon = ViewUtils.getDrawable(waypoint.getWaypointType().dotMarkerId, true);

        // Tint disabled waypoints
        final String geocode = waypoint.getGeocode();
        if (StringUtils.isNotBlank(geocode)) {
            final Geocache cache = DataStore.loadCache(geocode, LoadFlags.LOAD_CACHE_OR_DB);
            if (cache != null && (cache.isDisabled() || cache.isArchived())) {
                DrawableCompat.setTint(dotIcon, ResourcesCompat.getColor(res, R.color.cacheType_disabled, null));
            }
        }

        final CompositeDrawable.Builder builder = new CompositeDrawable.Builder();
        builder.addOwned(dotMarker);
        builder.addOwned(dotBackground);
        builder.add(dotIcon);
        return builder.build();
    }

    /**
     * Create a cache from a cache type to select the proper background shape
     *
     * @param res  Android Resources
     * @param type CacheType to get the icon for
     * @return Layered Drawable
     */
    public static Drawable getCacheTypeMarker(final Resources res, final CacheType type) {
        final Geocache tempCache = new Geocache();
        tempCache.setType(type);
        // user-defined should always use the hexagonal icon
        tempCache.setGeocode(type == CacheType.USER_DEFINED ? "ZZ1" : "GC1");
        return getTypeMarker(res, tempCache, false, false, true);
    }

    /**
     * Create a waypoint marker without background - basically the zoomed in waypoint icon
     *
     * @param res      Android Resources
     * @param waypoint Waypoint to get the icon for
     * @return Layered Drawable
     */
    public static Drawable getWaypointTypeMarker(final Resources res, final WaypointType waypoint) {
        final int hashcode = new HashCodeBuilder().append("waypointType").append(waypoint.markerId).toHashCode();

        synchronized (overlaysCache) {
            Drawable marker = badgeCache.get(hashcode);
            if (marker == null) {
                marker = createWaypointTypeMarker(res, waypoint);
                badgeCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Build the composite drawable for a waypoint marker without background - basically the zoomed in waypoint icon
     *
     * @param res      Android Resources
     * @param waypoint Waypoint to get the icon for
     * @return Layered Drawable
     */
    private static Drawable createWaypointTypeMarker(final Resources res, final WaypointType waypoint) {
        final Drawable waypointMarker = ViewUtils.getDrawable(waypoint.markerId, true);
        // Crop the empty border in logical coordinates, preserving half-pixel offsets.
        final float iconSize = DisplayUtils.getPxFromDp(res, 19f, 1);
        final float offset = (waypointMarker.getIntrinsicWidth() - iconSize) / 2.0f;
        return new CompositeDrawable.Builder(iconSize, iconSize)
                .add(waypointMarker, new RectF(-offset, -offset,
                        waypointMarker.getIntrinsicWidth() - offset, waypointMarker.getIntrinsicHeight() - offset))
                .build();
    }

    private static int getMainMarkerId(final Geocache cache, final boolean bigSmileys, @Nullable final Integer loggedMarkerId) {
        if (bigSmileys) {
            if (loggedMarkerId != null) {
                return loggedMarkerId;
            } else if (cache.hasUserModifiedCoords()) {
                return R.drawable.marker_usermodifiedcoords;
            }
        }
        return cache.getType().iconId;
    }

    /** report problem of offline log, as NOTE logs may be NM or NA logs with different markers */
    @Nullable
    private static ReportProblemType getOfflineLogReportProblem(final Geocache cache) {
        final LogEntry offlineLog = cache.getOfflineLog();
        return offlineLog != null ? offlineLog.reportProblem : null;
    }

    @Nullable
    private static Integer getMarkerIdIfLogged(final Geocache cache) {
        // Resolve unknown offline-log presence before choosing an icon or building its cache key.
        if (cache.isOwner() && !cache.hasLogOffline()) {
            return R.drawable.marker_own;
        } else if (cache.isFound()) {
            return R.drawable.marker_found;
            // if not, perhaps logged offline
        } else if (cache.hasLogOffline()) {
            final LogEntry offlineLog = cache.getOfflineLog();
            final LogType offlineLogType = offlineLog == null ? null : offlineLog.logType;
            // logs of type NOTE may have a NA/NM log attached to them
            if (offlineLogType == LogType.NOTE) {
                if (offlineLog.reportProblem == ReportProblemType.ARCHIVE) {
                    return R.drawable.marker_archive;
                } else if (offlineLog.reportProblem != ReportProblemType.NO_PROBLEM) {
                    return R.drawable.marker_maintenance;
                }
            }
            return offlineLogType == null ? R.drawable.marker_found_offline : offlineLogType.getOfflineLogOverlay();
            // an offline log is more important than a DNF
        } else if (cache.isDNF()) {
            return R.drawable.marker_not_found_offline;
        } else if (cache.hasWillAttendForFutureEvent()) {
            return R.drawable.marker_calendar;
        }
        return null;
    }

    private static boolean showBigSmileys(final CacheListType cacheListType) {
        return Settings.isBigSmileysEnabled() && showPin(cacheListType);
    }

    /**
     * adds list markers to drawable given by builder
     */
    private static void addListMarkers(final Resources res, final CompositeDrawable.Builder builder, final List<String> assignedMarkers, final boolean forCaches, final float scaling) {
        if (!assignedMarkers.isEmpty()) {
            builder.addOwned(getEmojiDrawable(res, assignedMarkers.get(0), forCaches ? "listMarkerForCache" : "listMarkerForWaypoint", scaling), Gravity.CENTER_VERTICAL | Gravity.LEFT);
            if (assignedMarkers.size() > 1) {
                builder.addOwned(getEmojiDrawable(res, assignedMarkers.get(1), forCaches ? "listMarkerForCache" : "listMarkerForWaypoint", scaling), Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            }
        }
    }

    /**
     * Conditional expression to choose if we need the pin on markers (on map).
     *
     * @param cacheListType The cache list currently used
     * @return True if the background circle should be displayed
     */
    private static boolean showPin(@Nullable final CacheListType cacheListType) {
        return cacheListType == null;
    }

    /**
     * Conditional expression to choose if we need the floppy overlay or not.
     *
     * @param cacheListType The cache list currently used
     * @return True if the floppy overlay should be displayed
     */
    private static boolean showFloppyOverlay(@Nullable final CacheListType cacheListType) {
        return cacheListType != CacheListType.OFFLINE; // also covers null check
    }

    private static void readLists() {
        if (!listsRead) {
            list2marker.clear();
            final List<StoredList> lists = DataStore.getLists();
            for (final StoredList temp : lists) {
                if (StringUtils.isNotBlank(temp.emojiMarker)) {
                    list2marker.put(temp.id, temp.emojiMarker);
                }
            }
            listsRead = true;
        }
    }

    public static void resetLists() {
        listsRead = false;
    }

    private static List<String> getAssignedMarkers(final Geocache cache) {
        final Set<Integer> lists = cache.getLists();
        final boolean conditionalMarkers = Settings.isConditionalCacheMarkersEnabled();
        if (lists.isEmpty() && !conditionalMarkers) {
            return Collections.emptyList();
        }
        final List<String> result = new ArrayList<>(MAX_MARKERS);

        //filter markers
        if (conditionalMarkers) {
            result.addAll(NamedFilter.getMarkersForCache(cache, MAX_MARKERS));
            if (result.size() >= MAX_MARKERS) {
                return result;
            }
        }

        //list markers
        if (!lists.isEmpty()) {
            readLists();
        }
        for (final Integer list : lists) {
            final String markerId = list2marker.get(list);
            if (markerId != null) {
                result.add(markerId);
                if (result.size() >= MAX_MARKERS) {
                    break;
                }
            }
        }

        return result;
    }

    private static Drawable getDTRatingMarker(final Resources res, final boolean supportsRating, final float difficulty, final float terrain) {
        final int hashcode = new HashCodeBuilder().append("dtRating").append(difficulty + "" + terrain).append(supportsRating).toHashCode(); // String encoding avoids paired negative float hash collisions.

        synchronized (overlaysCache) {
            Drawable marker = badgeCache.get(hashcode);
            if (marker == null) {
                marker = createDTRatingMarker(res, supportsRating, difficulty, terrain, 1.0f);
                badgeCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    /**
     * Create a drawable showing the caches difficulty and terrain rating. If the connector doesn't support D/T show a "-" instead, if the info is missing (not loaded) a "?"
     * @param res           Resources bundle
     * @param difficulty    Difficulty rating
     * @param terrain       Terrain rating
     * @return              Drawable composed of round background and foreground showing the ratings
     */
    public static Drawable createDTRatingMarker(final Resources res, final boolean supportsRating, final float difficulty, final float terrain, final float scaling) {
        final Drawable background = ViewUtils.getDrawable(R.drawable.marker_empty, true);
        final CompositeDrawable.Builder builder = new CompositeDrawable.Builder();
        builder.add(background);

        if (!supportsRating) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_rating_notsupported, true));
        } else if (difficulty < 0.5 && terrain < 0.5) {
            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_rating_notavailable, true));
        } else {
            final String packageName = CgeoApplication.getInstance().getPackageName();
            builder.addOwned(getDTRatingMarkerSection(res, packageName, "d", difficulty));
            builder.addOwned(getDTRatingMarkerSection(res, packageName, "t", terrain));

            builder.addOwned(ViewUtils.getDrawable(R.drawable.marker_rating_fg, true));
        }

        return builder.build(scaling);
    }

    @SuppressWarnings("DiscouragedApi")
    private static Drawable getDTRatingMarkerSection(final Resources res, final String packageName, final String ratingLetter, final float rating) {
        // ensure that rating is an integer between 0 and 50 in steps of 5
        final int r = Math.max(0, Math.min(Math.round(rating * 2) * 5, 50));
        if (StringUtils.containsNone(ratingLetter, 'd', 't') || r < 5) {
            return ResourcesCompat.getDrawable(res, R.drawable.marker_rating_notavailable, null);
        }
        return ResourcesCompat.getDrawable(res, res.getIdentifier("marker_rating_" + ratingLetter + "_" + r, "drawable", packageName), null);
    }

    @SuppressWarnings("DiscouragedApi")
    private static Drawable getStageNumberMarker(final Resources res, final int stageNum) {
        int counter = Math.max(stageNum, 1); // safeguard for stageNum == 0
        while (counter > 10) {
            counter = counter - 10;
        }
        final String packageName = CgeoApplication.getInstance().getPackageName();
        // if we are ever going to remove this feature, the corresponding drawables must be removed manually (as they have set tools:ignore="UnusedResources" to avoid false warnings)
        return ResourcesCompat.getDrawable(res, res.getIdentifier("marker_stagenum_" + counter, "drawable", packageName), null);
    }

    private static Drawable getEmojiDrawable(final Resources res, final String emoji, final String wantedSize, final float scaling) {
        final float scalingFactor;
        final float size;
        switch (wantedSize) {
            case "listMarkerForCache":
                scalingFactor = 1.2f;
                size = SIZE_LIST_MARKER_DP;
                break;
            case "listMarkerForWaypoint":
                scalingFactor = 1.2f;
                size = SIZE_LIST_MARKER_DP;
                break;
            case "iconMarkerForWaypoint":
                scalingFactor = 0.6f;
                size = SIZE_LIST_MARKER_DP;
                break;
            case "iconMarkerForCache":
                scalingFactor = 0.6f;
                size = SIZE_LIST_MARKER_DP;
                break;
            case "mainIconForCache":
                scalingFactor = (float) (Math.sqrt(0.5) * 1.15);
                size = SIZE_CACHE_MARKER_DP;
                break;
            case "mainIconForWaypoint":
                scalingFactor = (float) (Math.sqrt(0.5) * 1.15);
                size = SIZE_CACHE_MARKER_DP;
                break;
            default:
                scalingFactor = 1.2f;
                size = SIZE_CACHE_MARKER_DP;
        }
        final int logicalSize = DisplayUtils.getPxFromDp(res, size, scalingFactor);
        final int availableSize = Math.max(1, (int) Math.ceil(logicalSize * scaling));
        final String paintKey = wantedSize + ":" + availableSize;
        EmojiUtils.EmojiPaint paint = emojiPaintMap.get(paintKey);
        if (paint == null) {
            paint = new EmojiUtils.EmojiPaint(res, new Pair<>(availableSize, availableSize), availableSize, 0, DisplayUtils.calculateMaxFontsize(10, 1, 1000, availableSize));
            emojiPaintMap.put(paintKey, paint);
        }
        return withLogicalEmojiSize(EmojiUtils.getEmojiDrawable(paint, emoji), logicalSize);
    }

    private static Drawable withLogicalEmojiSize(final Drawable emoji, final int size) {
        // Rasterize at the final resolution, but retain unscaled layout dimensions in the composite.
        return new CompositeDrawable.Builder(size, size)
                .addOwned(emoji, Gravity.CENTER, size, size)
                .build();
    }

    private static float getCacheScalingFactor(final boolean applyScaling) {
        return applyScaling ? scalingFactorCacheIcons : 1;
    }

    private static float getWaypointScalingFactor(final boolean applyScaling) {
        return applyScaling ? scalingFactorWpIcons : 1;
    }

    private static Drawable getEmojiMarker(final Resources res, final String emoji, final float scaling) {
        final Drawable markerBg = ViewUtils.getDrawable(R.drawable.marker_empty, true);
        final CompositeDrawable.Builder markerBuilder = new CompositeDrawable.Builder();
        markerBuilder.addOwned(markerBg);
        markerBuilder.addOwned(getEmojiDrawable(res, emoji, "iconMarkerForWaypoint", scaling));
        return markerBuilder.build();
    }

    /**
     * Provide the composite drawable representing the cache type icon
     *
     * @param res   Android Resources
     * @param cache Geocache to get the icon for
     * @param withBorder    Draw a round border around the icon (for waypoint markers)
     * @param applyScaling  S
     * @return Layered Drawable
     */
    public static Drawable getTypeMarker(final Resources res, @NonNull final Geocache cache, final boolean withBorder, final boolean applyScaling, final boolean forCache) {
        final int hashcode = new HashCodeBuilder()
                .append("typeMarker")
                .append(cache.getType().id)
                .append(cache.isDisabled())
                .append(cache.isArchived())
                .append(withBorder)
                .append(forCache)
                .append(applyScaling)
                .toHashCode();

        synchronized (overlaysCache) {
            Drawable marker = badgeCache.get(hashcode);
            if (marker == null) {
                marker = createTypeMarker(res, cache, withBorder, applyScaling, forCache);
                badgeCache.put(hashcode, marker);
            }
            return marker;
        }
    }

    public static Drawable getTypeMarker(final Resources res, final Geocache cache) {
        return getTypeMarker(res, cache, false, false, false);
    }

    /**
     * Create the composite drawable representing the cache type icon
     *
     * @param res   Android Resources
     * @param cache Geocache to get the icon for
     * @param withBorder    Draw a round border around the icon (for waypoint markers)
     * @param applyScaling  S
     * @return Layered Drawable
     */
    private static Drawable createTypeMarker(final Resources res, final Geocache cache, final boolean withBorder, final boolean applyScaling, final boolean scaleForCache) {
        final float scalingFactor;
        if (scaleForCache) {
            scalingFactor = getCacheScalingFactor(applyScaling);
        } else {
            scalingFactor = getWaypointScalingFactor(applyScaling);
        }
        final Drawable markerBg;
        if (withBorder) {
            markerBg = ViewUtils.getDrawable(R.drawable.marker_empty, true);
        } else {
            markerBg = ViewUtils.getDrawable(R.drawable.marker_background, true);
        }
        final CompositeDrawable.Builder markerBuilder = new CompositeDrawable.Builder();
        markerBuilder.addOwned(markerBg);
        // cache type background color
        final int tintColor = (cache.isArchived() || cache.isDisabled()) ? R.color.cacheType_disabled : cache.getType().typeColor;
        final Drawable backgroundTemp;
        // special case for drawing the userdefined type icon in filter dialog
        if (!"ZZ1".equals(cache.getGeocode())) {
            backgroundTemp = ViewUtils.getDrawable(R.drawable.marker_background, true);
        } else {
            backgroundTemp = ViewUtils.getDrawable(R.drawable.dot_marker_other, true);
        }
        DrawableCompat.setTint(backgroundTemp, ResourcesCompat.getColor(res, tintColor, null));
        markerBuilder.addOwned(backgroundTemp);
        markerBuilder.addOwned(ViewUtils.getDrawable(cache.getType().markerId, true));
        return markerBuilder.build(scalingFactor);
    }

    // ------------------------------------------------------------------------
    // methods for highlighting selected cache on map (UnifiedMap)

    public static void addHighlighting(final INamedGeoCoordinate geoitem, final Resources res, final GeoItemLayer<String> nonClickableItemsLayer) {
        Bitmap b1 = null;
        float scalingFactor = 100f;
        if (geoitem instanceof Geocache) {
            b1 = MapMarkerUtils.getCacheMarker(res, (Geocache) geoitem, null, true).getBitmap();
            scalingFactor = scalingFactorCacheIcons;
        } else if (geoitem instanceof Waypoint) {
            b1 = MapMarkerUtils.getWaypointMarker(res, (Waypoint) geoitem, true, true).getBitmap();
            scalingFactor = scalingFactorWpIcons;
        }
        if (b1 != null) {
            final Bitmap b = ViewUtils.drawableToBitmap(CompositeDrawable.scale(ResourcesCompat.getDrawable(res, R.drawable.background_gc_hightlighted, null), scalingFactor));
            final GeoPrimitive gp = GeoPrimitive.createMarker(geoitem.getCoords(), GeoIcon.builder().setBitmap(b).setHotspot(GeoIcon.Hotspot.BOTTOM_CENTER).build()).buildUpon().setZLevel(LayerHelper.ZINDEX_CACHE_WAYPOINT_HIGHLIGHTER_MARKER).build();
            nonClickableItemsLayer.put(CACHE_WAYPOINT_HIGHLIGHTER_BACKGROUND, gp);
            final GeoPrimitive gp1 = GeoPrimitive.createMarker(geoitem.getCoords(), GeoIcon.builder().setBitmap(b1).setHotspot(GeoIcon.Hotspot.BOTTOM_CENTER).build()).buildUpon().setZLevel(LayerHelper.ZINDEX_CACHE_WAYPOINT_HIGHLIGHTER_GEOITEM).build();
            nonClickableItemsLayer.put(CACHE_WAYPOINT_HIGHLIGHTER_GEOITEM, gp1);
        }
    }

    public static void removeHighlighting(final GeoItemLayer<String> nonClickableItemsLayer) {
        nonClickableItemsLayer.remove(CACHE_WAYPOINT_HIGHLIGHTER_GEOITEM);
        nonClickableItemsLayer.remove(CACHE_WAYPOINT_HIGHLIGHTER_BACKGROUND);
    }
}
