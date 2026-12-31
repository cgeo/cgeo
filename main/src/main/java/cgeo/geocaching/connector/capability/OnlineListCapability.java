package cgeo.geocaching.connector.capability;

import cgeo.geocaching.SearchResult;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.models.GCList;
import cgeo.geocaching.models.Geocache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.List;

/**
 * Connector interface for the user's cache lists which are hosted at the connector's site (e.g. bookmark lists).
 * They are independent of c:geo's own lists: caches are copied from and to them on request only.
 */
public interface OnlineListCapability extends IConnector {

    /**
     * Whether the user can currently use online lists on this platform (e.g. account type, authorization).
     * Must not access the network.
     */
    boolean canUseOnlineLists();

    /**
     * Maximum number of caches on one online list
     */
    int getOnlineListMaxCaches();

    /**
     * Fetch the user's online lists
     *
     * @return the lists (might be empty), or null on error
     */
    @Nullable
    @WorkerThread
    List<GCList> getOnlineLists();

    /**
     * Fetch the caches of an online list. If the result is not complete, the remaining caches
     * are fetched by {@link ISearchByNextPage}.
     *
     * @return the caches, or null on error
     */
    @Nullable
    @WorkerThread
    SearchResult searchByOnlineList(@NonNull GCList list);

    /**
     * Create a new online list, visible for the user only
     *
     * @param caches the (non-empty) caches of this connector which the user wants to put on the new list. They are not added by this method.
     * @return result with the id of the new list
     */
    @NonNull
    @WorkerThread
    OnlineListResult createOnlineList(@NonNull String name, @NonNull List<Geocache> caches);

    /**
     * Add caches to an online list
     *
     * @param listId the id of the list ({@link GCList#getGuid()})
     * @param caches a non-empty list containing caches of this connector only
     */
    @NonNull
    @WorkerThread
    OnlineListResult addToOnlineList(@NonNull String listId, @NonNull List<Geocache> caches);

}
