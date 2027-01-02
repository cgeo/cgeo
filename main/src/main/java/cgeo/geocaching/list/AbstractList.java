package cgeo.geocaching.list;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

public abstract class AbstractList {

    public final int id;
    @NonNull
    public final String title;
    @StringRes
    protected final int titleResourceId;

    public AbstractList(final int id, @NonNull final String title) {
        this(id, title, 0);
    }

    public AbstractList(final int id, @NonNull final String title, @StringRes final int titleResourceId) {
        this.id = id;
        this.title = title;
        this.titleResourceId = titleResourceId;
    }

    public abstract String getTitleAndCount();

    public abstract boolean isConcrete();

    @NonNull
    public abstract String getTitle();

    public abstract int getNumberOfCaches();

    public void updateNumberOfCaches() {
    }

    @Nullable
    public static AbstractList getListById(final int listId) {
        return ListCache.getById(listId);
    }

    @Nullable
    public static StoredList getListByTitle(@NonNull final String title) {
        return ListCache.getByTitle(title);
    }

    /**
     * Return the given list, if it is a concrete list. Return the default list otherwise.
     */
    public static int getConcreteList(final int listId) {
        if (listId == PseudoList.ALL_LIST.id || listId == StoredList.TEMPORARY_LIST.id || listId == PseudoList.HISTORY_LIST.id || listId == PseudoList.NEW_LIST.id) {
            return StoredList.STANDARD_LIST_ID;
        }
        return listId;
    }

    @NonNull
    public String toString() {
        return getTitleAndCount();
    }

}
