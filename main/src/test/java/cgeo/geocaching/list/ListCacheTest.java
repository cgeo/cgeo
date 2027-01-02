package cgeo.geocaching.list;

import cgeo.geocaching.storage.DataStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class ListCacheTest {

    private FakeListDataSource fakeDataSource;

    @Before
    public void setUp() {
        fakeDataSource = new FakeListDataSource();
        ListCache.setDataSourceForTest(fakeDataSource);
        ListCache.invalidate();
    }

    @After
    public void tearDown() {
        ListCache.resetForTest();
    }

    @Test
    public void getAllLazilyLoadsFromDataSourceAndExcludesTemporaryList() {
        fakeDataSource.addRecord(100, "List A", null, false, 0);
        assertThat(fakeDataSource.fetchCount).isEqualTo(0);

        final List<StoredList> all = ListCache.getAll();

        assertThat(fakeDataSource.fetchCount).isEqualTo(1);
        assertThat(all).extracting(list -> list.id).containsExactly(100);
        assertThat(all).extracting(list -> list.id).doesNotContain(StoredList.TEMPORARY_LIST.id);
    }

    @Test
    public void getAllDoesNotTriggerAReload() {
        fakeDataSource.addRecord(100, "List A", null, false, 0);
        ListCache.getAll();
        assertThat(fakeDataSource.fetchCount).isEqualTo(1);

        ListCache.getAll();
        ListCache.getById(100);
        ListCache.getByTitle("List A");

        assertThat(fakeDataSource.fetchCount).isEqualTo(1);
    }

    @Test
    public void getByIdReturnsNullForUnknownId() {
        assertThat(ListCache.getById(12345)).isNull();
    }

    @Test
    public void getByIdFindsPseudoAndStoredLists() {
        fakeDataSource.addRecord(100, "List A", null, false, 0);

        assertThat(ListCache.getById(PseudoList.ALL_LIST.id)).isSameAs(PseudoList.ALL_LIST);
        assertThat(ListCache.getById(100)).isInstanceOf(StoredList.class);
    }

    @Test
    public void getByTitleFindsStoredListByTitle() {
        fakeDataSource.addRecord(100, "List A", null, false, 0);

        final StoredList found = ListCache.getByTitle("List A");

        assertThat(found).isNotNull();
        assertThat(found.id).isEqualTo(100);
    }

    @Test
    public void getByTitleReturnsNullForUnknownTitle() {
        assertThat(ListCache.getByTitle("does not exist")).isNull();
    }

    @Test
    public void createAddsNewListFindableByIdAndTitle() {
        final int newId = ListCache.create("New List", "X");

        assertThat(newId).isGreaterThanOrEqualTo(0);
        final AbstractList byId = ListCache.getById(newId);
        assertThat(byId).isInstanceOf(StoredList.class);
        assertThat(((StoredList) byId).emojiMarker).isEqualTo("X");
        assertThat(ListCache.getByTitle("New List").id).isEqualTo(newId);
    }

    @Test
    public void renameUpdatesTitleLookup() {
        final int id = ListCache.create("Old Name");

        assertThat(ListCache.rename(id, "New Name")).isTrue();

        assertThat(ListCache.getByTitle("Old Name")).isNull();
        assertThat(ListCache.getByTitle("New Name")).isNotNull();
        assertThat(ListCache.getById(id).getTitle()).isEqualTo("New Name");
    }

    @Test
    public void renameFailsWhenDataSourceRejectsIt() {
        final int id = ListCache.create("Old Name");
        fakeDataSource.rejectNextRename = true;

        assertThat(ListCache.rename(id, "New Name")).isFalse();
        assertThat(ListCache.getById(id).getTitle()).isEqualTo("Old Name");
    }

    @Test
    public void removeDropsListFromBothLookups() {
        final int id = ListCache.create("Removable");

        assertThat(ListCache.remove(id)).isTrue();

        assertThat(ListCache.getById(id)).isNull();
        assertThat(ListCache.getByTitle("Removable")).isNull();
    }

    @Test
    public void setEmojiPatchesExistingEntry() {
        final int id = ListCache.create("List with marker");

        assertThat(ListCache.setEmoji(id, "Y")).isTrue();

        assertThat(((StoredList) ListCache.getById(id)).emojiMarker).isEqualTo("Y");
    }

    @Test
    public void setPreventAskForDeletionPatchesExistingEntry() {
        final int id = ListCache.create("List with flag");

        assertThat(ListCache.setPreventAskForDeletion(id, true)).isTrue();

        assertThat(((StoredList) ListCache.getById(id)).preventAskForDeletion).isTrue();
    }

    @Test
    public void refreshAllCountsPatchesLastKnownCounts() {
        fakeDataSource.addRecord(100, "List A", null, false, 5);
        ListCache.getAll();

        fakeDataSource.setCount(100, 42);
        ListCache.refreshAllCounts();

        assertThat(((StoredList) ListCache.getById(100)).getLastKnownNumberOfCaches()).isEqualTo(42);
    }

    @Test
    public void invalidateForcesReloadOnNextAccess() {
        fakeDataSource.addRecord(100, "List A", null, false, 0);
        ListCache.getAll();
        assertThat(fakeDataSource.fetchCount).isEqualTo(1);

        fakeDataSource.addRecord(200, "List B", null, false, 0);
        ListCache.invalidate();
        final List<StoredList> all = ListCache.getAll();

        assertThat(fakeDataSource.fetchCount).isEqualTo(2);
        assertThat(all).extracting(list -> list.id).containsExactlyInAnyOrder(100, 200);
    }

    /** Simple in-memory fake of {@link ListCache.ListDataSource} for pure unit testing. */
    private static final class FakeListDataSource implements ListCache.ListDataSource {

        private final List<DataStore.ListRecord> records = new ArrayList<>();
        private int nextId = 100;
        private int fetchCount;
        private boolean rejectNextRename;

        void addRecord(final int id, final String title, @Nullable final String emojiMarker, final boolean preventAskForDeletion, final int count) {
            records.add(new DataStore.ListRecord(id, title, emojiMarker, preventAskForDeletion, count));
        }

        void setCount(final int id, final int count) {
            for (int i = 0; i < records.size(); i++) {
                final DataStore.ListRecord record = records.get(i);
                if (record.id == id) {
                    records.set(i, new DataStore.ListRecord(record.id, record.title, record.emojiMarker, record.preventAskForDeletion, count));
                    return;
                }
            }
        }

        @NonNull
        @Override
        public List<DataStore.ListRecord> fetchAllListRecords() {
            fetchCount++;
            return new ArrayList<>(records);
        }

        @Override
        public int dbCreateList(@NonNull final String name) {
            final int id = nextId++;
            records.add(new DataStore.ListRecord(id, name, null, false, 0));
            return id;
        }

        @Override
        public boolean dbRenameList(final int id, @NonNull final String name) {
            if (rejectNextRename) {
                rejectNextRename = false;
                return false;
            }
            for (int i = 0; i < records.size(); i++) {
                final DataStore.ListRecord record = records.get(i);
                if (record.id == id) {
                    records.set(i, new DataStore.ListRecord(record.id, name, record.emojiMarker, record.preventAskForDeletion, record.count));
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean dbRemoveList(final int id) {
            return records.removeIf(record -> record.id == id);
        }

        @Override
        public boolean dbSetListEmoji(final int id, @Nullable final String emoji) {
            for (int i = 0; i < records.size(); i++) {
                final DataStore.ListRecord record = records.get(i);
                if (record.id == id) {
                    records.set(i, new DataStore.ListRecord(record.id, record.title, emoji, record.preventAskForDeletion, record.count));
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean dbSetListPreventAskForDeletion(final int id, final boolean prevent) {
            for (int i = 0; i < records.size(); i++) {
                final DataStore.ListRecord record = records.get(i);
                if (record.id == id) {
                    records.set(i, new DataStore.ListRecord(record.id, record.title, record.emojiMarker, prevent, record.count));
                    return true;
                }
            }
            return false;
        }

        @Override
        public void dbRenameListPrefix(@NonNull final String from, @NonNull final String to) {
            // not exercised by these tests
        }

        @NonNull
        @Override
        public List<String> dbGetListHierarchy() {
            return new ArrayList<>();
        }
    }
}
