package cgeo.geocaching.list;

import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.EmojiUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class StoredList extends AbstractList {
    private static final int TEMPORARY_LIST_ID = 0;
    public static final StoredList TEMPORARY_LIST = ListCache.register(new StoredList(TEMPORARY_LIST_ID, "<temporary>", EmojiUtils.NO_EMOJI, true, 0)); // Never displayed
    public static final int STANDARD_LIST_ID = 1;
    public final boolean preventAskForDeletion;
    /** emoji assigned to this list as its marker, or null/empty for "none" */
    @Nullable public final String emojiMarker;
    /** only valid as of the last time it was explicitly (re)read from the DB, see {@link #getNumberOfCaches()} */
    private volatile int lastKnownCount;

    StoredList(final int id, final String title, @Nullable final String emojiMarker, final boolean preventAskForDeletion, final int count) {
        super(id, title, 0);
        this.emojiMarker = emojiMarker;
        this.preventAskForDeletion = preventAskForDeletion;
        this.lastKnownCount = count;
    }

    @Override
    public String getTitleAndCount() {
        return title + " [" + lastKnownCount + "]";
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + id;
        return result;
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof StoredList)) {
            return false;
        }
        return id == ((StoredList) obj).id;
    }

    /**
     * Get the list title.
     */
    @Override
    @NonNull
    public String getTitle() {
        return title;
    }

    /**
     * Returns the number of caches in this list as of the last time it was explicitly refreshed
     * (initial load, {@link #getNumberOfCaches()}, or {@link ListCache#refreshAllCounts()}).
     * Does not access the database.
     */
    public int getLastKnownNumberOfCaches() {
        return lastKnownCount;
    }

    /** Used exclusively by {@link ListCache#refreshAllCounts()} to patch the count in place. */
    void setLastKnownNumberOfCaches(final int count) {
        this.lastKnownCount = count;
    }

    /**
     * Issues a fresh, single-list count query against the database, updates
     * {@link #getLastKnownNumberOfCaches()} as a side effect, and returns the fresh value.
     */
    @Override
    public int getNumberOfCaches() {
        lastKnownCount = DataStore.dbCountCachesInList(id);
        return lastKnownCount;
    }

    @Override
    public void updateNumberOfCaches() {
        getNumberOfCaches();
    }

    @Override
    public boolean isConcrete() {
        return true;
    }

}

