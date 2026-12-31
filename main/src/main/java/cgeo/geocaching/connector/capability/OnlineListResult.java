package cgeo.geocaching.connector.capability;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Result of changing an online list, see {@link OnlineListCapability}
 */
public final class OnlineListResult {

    private static final int UNKNOWN = -1;

    private final boolean success;
    @Nullable private final String listId;
    @Nullable private final String errorMessage;
    private final int added;
    private final int alreadyOnList;
    private final int rejected;

    private OnlineListResult(final boolean success, @Nullable final String listId, @Nullable final String errorMessage, final int added, final int alreadyOnList, final int rejected) {
        this.success = success;
        this.listId = listId;
        this.errorMessage = errorMessage;
        this.added = added;
        this.alreadyOnList = alreadyOnList;
        this.rejected = rejected;
    }

    /**
     * @param errorMessage explanation of the platform for the user, if there is one
     */
    @NonNull
    public static OnlineListResult failed(@Nullable final String errorMessage) {
        return new OnlineListResult(false, null, errorMessage, UNKNOWN, 0, 0);
    }

    /**
     * The list was created or changed, but the platform does not tell any details
     */
    @NonNull
    public static OnlineListResult success(@NonNull final String listId) {
        return new OnlineListResult(true, listId, null, UNKNOWN, 0, 0);
    }

    /**
     * Result of adding caches with numbers reported by the platform
     *
     * @param complete false if an error occurred before all caches were processed
     * @param rejected number of caches which the platform didn't accept (e.g. because they don't exist anymore)
     */
    @NonNull
    public static OnlineListResult added(final boolean complete, @NonNull final String listId, final int added, final int alreadyOnList, final int rejected) {
        return new OnlineListResult(complete, listId, null, added, alreadyOnList, rejected);
    }

    public boolean isSuccess() {
        return success;
    }

    /**
     * the id of the created or changed list
     */
    @Nullable
    public String getListId() {
        return listId;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    /** whether the platform reported how many caches were added */
    public boolean hasCounts() {
        return added != UNKNOWN;
    }

    public int getAdded() {
        return Math.max(0, added);
    }

    public int getAlreadyOnList() {
        return alreadyOnList;
    }

    public int getRejected() {
        return rejected;
    }
}
