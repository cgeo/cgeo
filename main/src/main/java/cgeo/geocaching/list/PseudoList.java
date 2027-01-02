package cgeo.geocaching.list;

import cgeo.geocaching.R;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.functions.Func0;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

public final class PseudoList extends AbstractList {
    private static final int ALL_LIST_ID = 2;
    private static final int NEW_LIST_ID = 3;
    private static final int HISTORY_LIST_ID = 4;

    public final @DrawableRes int drawableId;
    private final Func0<Integer> countSupplier;

    /**
     * list entry to show all caches
     */
    public static final PseudoList ALL_LIST = new PseudoList(ALL_LIST_ID, R.string.list_all_lists, R.drawable.ic_menu_list_group, DataStore::getAllCachesCount);

    /**
     * list entry to create a new list
     */
    public static final PseudoList NEW_LIST = new PseudoList(NEW_LIST_ID, R.string.list_menu_create, R.drawable.ic_menu_add, () -> -1);

    /**
     * list entry to show log history
     */
    public static final PseudoList HISTORY_LIST = new PseudoList(HISTORY_LIST_ID, R.string.menu_history, R.drawable.ic_menu_recent_history, () -> DataStore.getAllStoredCachesCount(HISTORY_LIST_ID));

    /**
     * private constructor to have all instances as constants in the class
     */
    private PseudoList(final int id, @StringRes final int titleResourceId, @DrawableRes final int iconResId, final Func0<Integer> countSupplier) {
        super(id, "", titleResourceId);
        this.drawableId = iconResId;
        this.countSupplier = countSupplier;
        ListCache.register(this);
    }

    @Override
    public String getTitleAndCount() {
        return "<" + getTitle() + ">";
    }

    @Override
    @NonNull
    public String getTitle() {
        // Dynamically retrieve the localized string to support language changes
        if (titleResourceId != 0) {
            return LocalizationUtils.getString(titleResourceId);
        }
        return title;
    }

    @Override
    public int getNumberOfCaches() {
        return countSupplier.call();
    }

    @Override
    public boolean isConcrete() {
        return false;
    }

}
