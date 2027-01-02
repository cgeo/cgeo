package cgeo.geocaching.list;

import cgeo.geocaching.storage.DataStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Centralized, authoritative in-memory registry for all {@link AbstractList} instances
 * ({@link PseudoList} singletons and {@link StoredList} instances), replacing the previous
 * {@code AbstractList.LISTS} static field.
 *
 * <p><b>Lock ordering (mandatory, to avoid deadlock):</b> the only allowed order is
 * {@code ListCache} lock -&gt; {@code DataStore} lock. {@code DataStore} must never call into
 * {@code ListCache} while holding any of its own locks (neither {@code withChangeLock} nor
 * {@code withAccessLock}), since {@code ListCache} methods may in turn call into
 * {@code DataStore} while holding the {@code ListCache} lock.</p>
 */
public final class ListCache {

    /** Package-private so it can be faked in pure JUnit tests (see {@link #setDataSourceForTest}). */
    interface ListDataSource {
        @NonNull List<DataStore.ListRecord> fetchAllListRecords();

        int dbCreateList(@NonNull String name);

        boolean dbRenameList(int id, @NonNull String name);

        boolean dbRemoveList(int id);

        boolean dbSetListEmoji(int id, @Nullable String emoji);

        boolean dbSetListPreventAskForDeletion(int id, boolean prevent);

        void dbRenameListPrefix(@NonNull String from, @NonNull String to);

        @NonNull List<String> dbGetListHierarchy();
    }

    private static final ListDataSource DEFAULT_DATA_SOURCE = new ListDataSource() {
        @NonNull
        @Override
        public List<DataStore.ListRecord> fetchAllListRecords() {
            return DataStore.fetchAllListRecords();
        }

        @Override
        public int dbCreateList(@NonNull final String name) {
            return DataStore.dbCreateList(name);
        }

        @Override
        public boolean dbRenameList(final int id, @NonNull final String name) {
            return DataStore.dbRenameList(id, name) > 0;
        }

        @Override
        public boolean dbRemoveList(final int id) {
            return DataStore.dbRemoveList(id);
        }

        @Override
        public boolean dbSetListEmoji(final int id, @Nullable final String emoji) {
            return DataStore.dbSetListEmoji(id, emoji) > 0;
        }

        @Override
        public boolean dbSetListPreventAskForDeletion(final int id, final boolean prevent) {
            return DataStore.dbSetListPreventAskForDeletion(id, prevent) > 0;
        }

        @Override
        public void dbRenameListPrefix(@NonNull final String from, @NonNull final String to) {
            DataStore.dbRenameListPrefix(from, to);
        }

        @NonNull
        @Override
        public List<String> dbGetListHierarchy() {
            return DataStore.dbGetListHierarchy();
        }
    };

    private static ListDataSource dataSource = DEFAULT_DATA_SOURCE;

    private static final ReentrantReadWriteLock LOCK = new ReentrantReadWriteLock();

    private static volatile boolean loaded = false;

    private static Map<Integer, AbstractList> byId = new HashMap<>();
    private static Map<String, Integer> idByTitle = new HashMap<>();

    private ListCache() {
        // utility class
    }

    /**
     * Registers a (not yet cached) list into the registry. Used by {@link PseudoList}'s
     * constructor and by {@link StoredList#TEMPORARY_LIST}'s field initializer. Must not be
     * called for ordinary {@link StoredList} instances created via {@link #create}/{@link #rename}
     * etc. -- those are inserted into the maps directly by their caller, under the write lock.
     *
     * @return {@code list}, so this can be used inline in a field initializer
     */
    static <T extends AbstractList> T register(final T list) {
        LOCK.writeLock().lock();
        try {
            byId.put(list.id, list);
            if (list instanceof StoredList) {
                idByTitle.put(list.title, list.id);
            }
        } finally {
            LOCK.writeLock().unlock();
        }
        return list;
    }

    /** Assumes the caller already holds the write lock. */
    private static void seedStatics(final Map<Integer, AbstractList> targetById, final Map<String, Integer> targetIdByTitle) {
        targetById.put(PseudoList.ALL_LIST.id, PseudoList.ALL_LIST);
        targetById.put(PseudoList.NEW_LIST.id, PseudoList.NEW_LIST);
        targetById.put(PseudoList.HISTORY_LIST.id, PseudoList.HISTORY_LIST);
        targetById.put(StoredList.TEMPORARY_LIST.id, StoredList.TEMPORARY_LIST);
        targetIdByTitle.put(StoredList.TEMPORARY_LIST.title, StoredList.TEMPORARY_LIST.id);
    }

    /** Assumes the caller already holds the write lock. */
    private static void reloadAllLocked() {
        final Map<Integer, AbstractList> newById = new HashMap<>();
        final Map<String, Integer> newIdByTitle = new HashMap<>();
        seedStatics(newById, newIdByTitle);
        for (final DataStore.ListRecord record : dataSource.fetchAllListRecords()) {
            final StoredList list = new StoredList(record.id, record.title, record.emojiMarker, record.preventAskForDeletion, record.count);
            newById.put(list.id, list);
            newIdByTitle.put(list.title, list.id);
        }
        byId = newById;
        idByTitle = newIdByTitle;
        loaded = true;
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        LOCK.writeLock().lock();
        try {
            if (!loaded) {
                reloadAllLocked();
            }
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    @Nullable
    public static AbstractList getById(final int id) {
        ensureLoaded();
        LOCK.readLock().lock();
        try {
            return byId.get(id);
        } finally {
            LOCK.readLock().unlock();
        }
    }

    @Nullable
    public static StoredList getByTitle(@NonNull final String title) {
        ensureLoaded();
        LOCK.readLock().lock();
        try {
            final Integer id = idByTitle.get(title);
            if (id == null) {
                return null;
            }
            final AbstractList list = byId.get(id);
            return list instanceof StoredList ? (StoredList) list : null;
        } finally {
            LOCK.readLock().unlock();
        }
    }

    @NonNull
    public static List<StoredList> getAll() {
        ensureLoaded();
        LOCK.readLock().lock();
        try {
            final List<StoredList> result = new ArrayList<>();
            for (final AbstractList list : byId.values()) {
                if (list instanceof StoredList && list.id != StoredList.TEMPORARY_LIST.id) {
                    result.add((StoredList) list);
                }
            }
            return result;
        } finally {
            LOCK.readLock().unlock();
        }
    }

    public static int create(@NonNull final String name) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            final int newId = dataSource.dbCreateList(name);
            if (newId < 0) {
                return newId;
            }
            final StoredList list = new StoredList(newId, name, null, false, 0);
            byId.put(list.id, list);
            idByTitle.put(list.title, list.id);
            return newId;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static int create(@NonNull final String name, @Nullable final String emoji) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            final int newId = dataSource.dbCreateList(name);
            if (newId < 0) {
                return newId;
            }
            dataSource.dbSetListEmoji(newId, emoji);
            final StoredList list = new StoredList(newId, name, emoji, false, 0);
            byId.put(list.id, list);
            idByTitle.put(list.title, list.id);
            return newId;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static boolean rename(final int id, @NonNull final String newName) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            if (!dataSource.dbRenameList(id, newName)) {
                return false;
            }
            final AbstractList existing = byId.get(id);
            if (existing instanceof StoredList) {
                final StoredList old = (StoredList) existing;
                final StoredList replacement = new StoredList(id, newName, old.emojiMarker, old.preventAskForDeletion, old.getLastKnownNumberOfCaches());
                byId.put(id, replacement);
                idByTitle.remove(old.title);
                idByTitle.put(newName, id);
            }
            return true;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static boolean remove(final int id) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            if (!dataSource.dbRemoveList(id)) {
                return false;
            }
            final AbstractList removed = byId.remove(id);
            if (removed != null) {
                idByTitle.remove(removed.title);
            }
            return true;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static boolean setEmoji(final int id, @Nullable final String emoji) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            if (!dataSource.dbSetListEmoji(id, emoji)) {
                return false;
            }
            final AbstractList existing = byId.get(id);
            if (existing instanceof StoredList) {
                final StoredList old = (StoredList) existing;
                final StoredList replacement = new StoredList(id, old.title, emoji, old.preventAskForDeletion, old.getLastKnownNumberOfCaches());
                byId.put(id, replacement);
            }
            return true;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static boolean setPreventAskForDeletion(final int id, final boolean prevent) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            if (!dataSource.dbSetListPreventAskForDeletion(id, prevent)) {
                return false;
            }
            final AbstractList existing = byId.get(id);
            if (existing instanceof StoredList old) {
                final StoredList replacement = new StoredList(id, old.title, old.emojiMarker, prevent, old.getLastKnownNumberOfCaches());
                byId.put(id, replacement);
            }
            return true;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static void renamePrefix(@NonNull final String from, @NonNull final String to) {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            dataSource.dbRenameListPrefix(from, to);
            reloadAllLocked();
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    @NonNull
    public static List<String> getHierarchy() {
        return dataSource.dbGetListHierarchy();
    }

    public static void refreshAllCounts() {
        LOCK.writeLock().lock();
        try {
            ensureLoaded();
            for (final DataStore.ListRecord record : dataSource.fetchAllListRecords()) {
                final AbstractList existing = byId.get(record.id);
                if (existing instanceof StoredList) {
                    ((StoredList) existing).setLastKnownNumberOfCaches(record.count);
                }
            }
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public static void reloadAll() {
        LOCK.writeLock().lock();
        try {
            reloadAllLocked();
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    /**
     * Drops all cached identity data so the next call to any read/write method transparently
     * triggers a fresh {@link #reloadAll()}. Used after {@code DataStore.restoreDatabaseInternal()}
     * replaces the whole SQLite file via a raw file copy, bypassing {@code ListCache} entirely.
     * Must never be called while holding a {@code DataStore} lock.
     */
    public static void invalidate() {
        LOCK.writeLock().lock();
        try {
            final Map<Integer, AbstractList> newById = new HashMap<>();
            final Map<String, Integer> newIdByTitle = new HashMap<>();
            seedStatics(newById, newIdByTitle);
            byId = newById;
            idByTitle = newIdByTitle;
            loaded = false;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    static void setDataSourceForTest(final ListDataSource testDataSource) {
        dataSource = testDataSource;
    }

    static void resetForTest() {
        dataSource = DEFAULT_DATA_SOURCE;
        invalidate();
    }
}
