package cgeo.geocaching.command;

import cgeo.geocaching.R;
import cgeo.geocaching.list.AbstractList;
import cgeo.geocaching.list.ListCache;
import cgeo.geocaching.list.StoredList;
import cgeo.geocaching.list.StoredListUserInterface;
import cgeo.geocaching.utils.LocalizationUtils;

import android.app.Activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public abstract class RenameListCommand extends AbstractCommand {

    private final int listId;
    private String oldName;

    public RenameListCommand(@NonNull final Activity context, final int listId) {
        super(context);
        this.listId = listId;
    }

    @Override
    public void execute() {
        final StoredList list = (StoredList) AbstractList.getListById(listId);
        oldName = list.getTitle();
        new StoredListUserInterface(getContext()).promptForListRename(listId, RenameListCommand.super::execute);
    }

    @Override
    protected void doCommand() {
        // do nothing, has already been handled by input dialog in execute()
    }

    @Override
    protected void undoCommand() {
        ListCache.rename(listId, oldName);
    }

    @Override
    @Nullable
    protected String getResultMessage() {
        return LocalizationUtils.getString(R.string.command_rename_list_result);
    }

}
