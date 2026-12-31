package cgeo.geocaching.connector.capability;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Result of changing an online list, see {@link OnlineListCapability}
 */
public final class OnlineListResult {

    private final boolean success;
    @Nullable private final String listId;
    @Nullable private final String errorMessage;

    private OnlineListResult(final boolean success, @Nullable final String listId, @Nullable final String errorMessage) {
        this.success = success;
        this.listId = listId;
        this.errorMessage = errorMessage;
    }

    /**
     * @param errorMessage explanation of the platform for the user, if there is one
     */
    @NonNull
    public static OnlineListResult failed(@Nullable final String errorMessage) {
        return new OnlineListResult(false, null, errorMessage);
    }

    @NonNull
    public static OnlineListResult success(@NonNull final String listId) {
        return new OnlineListResult(true, listId, null);
    }

    public boolean isSuccess() {
        return success;
    }

    /**
     * the id of the created or changed list, null if not successful
     */
    @Nullable
    public String getListId() {
        return listId;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }
}
