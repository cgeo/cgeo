package cgeo.geocaching.list;

import cgeo.geocaching.R;
import cgeo.geocaching.SearchResult;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.connector.capability.ISearchByNextPage;
import cgeo.geocaching.connector.capability.OnlineListCapability;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.enumerations.StatusCode;
import cgeo.geocaching.models.GCList;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.service.CacheDownloaderService;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;

import android.app.Activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Stores online lists on a c:geo list if their platform does not offer them as a file
 */
public final class OnlineListDownloader {

    private OnlineListDownloader() {
        // utility class
    }

    /**
     * Puts the caches of the online lists on a c:geo list and starts downloading their details in the background.
     * Lists which are available as a file are ignored (see {@link cgeo.geocaching.files.GPXImporter}).
     *
     * @param onListChanged called on the UI thread after the caches have been put on the list
     */
    public static void download(@NonNull final Activity activity, @NonNull final List<GCList> onlineLists, final int listId, @NonNull final Runnable onListChanged) {
        final List<GCList> lists = onlineLists.stream().filter(list -> !list.hasDownloadFile()).collect(Collectors.toList());
        if (lists.isEmpty()) {
            return;
        }

        final Set<String> geocodes = new LinkedHashSet<>();
        AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler, () -> {
            for (final GCList list : lists) {
                final Set<String> listGeocodes = fetchGeocodes(list);
                if (listGeocodes == null) {
                    ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.err_download_fail) + " " + list.getName());
                } else {
                    geocodes.addAll(listGeocodes);
                }
            }
            putOnList(geocodes, listId);
        }, () -> {
            if (geocodes.isEmpty() || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            onListChanged.run();
            CacheDownloaderService.downloadCachesToList(activity, geocodes, listId);
        });
    }

    /**
     * @return geocodes of all caches on the online list, or null if they could not be fetched completely
     */
    @Nullable
    @WorkerThread
    static Set<String> fetchGeocodes(@NonNull final GCList list) {
        final OnlineListCapability connector = list.getOnlineListConnector();
        if (connector == null || !connector.isActive()) {
            return null;
        }
        final Set<String> geocodes = new LinkedHashSet<>();
        SearchResult page = connector.searchByOnlineList(list);
        while (page != null && page.getError() == StatusCode.NO_ERROR) {
            final boolean anyNew = geocodes.addAll(page.getGeocodes());
            if (page.getTotalCount() <= page.getCount()) {
                return geocodes;
            }
            if (!anyNew || !(connector instanceof ISearchByNextPage)) {
                return null;
            }
            page = ((ISearchByNextPage) connector).searchByNextPage(page.getConnectorContext(connector));
        }
        return null;
    }

    @WorkerThread
    private static void putOnList(@NonNull final Set<String> geocodes, final int listId) {
        final Set<String> unsaved = new LinkedHashSet<>(DataStore.getUnsavedGeocodes(geocodes));
        final List<Geocache> newCaches = new ArrayList<>();
        final List<Geocache> storedCaches = new ArrayList<>();
        for (final Geocache cache : DataStore.loadCaches(geocodes, LoadFlags.LOAD_CACHE_OR_DB)) {
            (unsaved.contains(cache.getGeocode()) ? newCaches : storedCaches).add(cache);
        }
        // new caches get stored with the data of the list, so they are on the list even if downloading the details fails
        for (final Geocache cache : newCaches) {
            cache.getLists().add(listId);
        }
        DataStore.saveCaches(newCaches, EnumSet.of(LoadFlags.SaveFlag.DB));
        DataStore.addToList(storedCaches, listId);
    }
}
