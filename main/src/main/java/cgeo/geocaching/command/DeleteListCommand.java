package cgeo.geocaching.command;

import cgeo.geocaching.R;
import cgeo.geocaching.SearchResult;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.list.AbstractList;
import cgeo.geocaching.list.ListCache;
import cgeo.geocaching.list.StoredList;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.LocalizationUtils;

import android.app.Activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Set;

public abstract class DeleteListCommand extends AbstractCommand {

    private final int listId;
    private Set<String> geocodes;
    private String listName;
    @Nullable private String markerId;
    private boolean preventAskForDeletion;

    protected DeleteListCommand(@NonNull final Activity context, final int listId) {
        super(context);
        this.listId = listId;
    }

    @Override
    protected void doCommand() {
        final SearchResult caches = DataStore.getBatchOfStoredCaches(null, listId);
        geocodes = caches.getGeocodes();
        // remember list details, as we have to create a new list eventually
        final StoredList list = (StoredList) AbstractList.getListById(listId);
        listName = list.getTitle();
        markerId = list.emojiMarker;
        preventAskForDeletion = list.preventAskForDeletion;
        ListCache.remove(listId);
    }

    @Override
    @SuppressWarnings("unused")
    protected void undoCommand() {
        // attention, this is not necessarily the same ID anymore
        final int newListId = ListCache.create(listName, markerId);
        if (preventAskForDeletion) {
            ListCache.setPreventAskForDeletion(newListId, true);
        }

        final Set<Geocache> caches = DataStore.loadCaches(geocodes, LoadFlags.LOAD_CACHE_OR_DB);
        DataStore.addToList(caches, newListId);
    }

    @Override
    @Nullable
    protected String getResultMessage() {
        return LocalizationUtils.getString(R.string.command_delete_list_result);
    }

}
