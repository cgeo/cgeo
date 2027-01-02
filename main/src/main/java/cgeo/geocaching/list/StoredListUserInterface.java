package cgeo.geocaching.list;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.activity.Keyboard;
import cgeo.geocaching.databinding.InputWithParentDialogBinding;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.ImageParam;
import cgeo.geocaching.ui.SimpleItemListModel;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.InputWithParentDialog;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.CommonUtils;
import cgeo.geocaching.utils.EmojiUtils;
import cgeo.geocaching.utils.ItemGroup;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.functions.Action1;

import android.app.Activity;
import android.text.InputType;
import android.view.LayoutInflater;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.lang.ref.WeakReference;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.android.material.textfield.TextInputEditText;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

public class StoredListUserInterface {
    private final WeakReference<Activity> activityRef;

    public static final String GROUP_SEPARATOR = ":";

    public StoredListUserInterface(@NonNull final Activity activity) {
        this.activityRef = new WeakReference<>(activity);
    }

    public void promptForListSelection(final int titleId, @NonNull final Action1<Integer> runAfterwards, final boolean onlyConcreteLists, final int exceptListId) {
        promptForListSelection(titleId, runAfterwards, onlyConcreteLists, Collections.singleton(exceptListId), -1, ListNameMemento.EMPTY);
    }

    public void promptForMultiListSelection(final int titleId, @NonNull final Action1<Set<Integer>> runAfterwards, final boolean onlyConcreteLists, final Set<Integer> currentListIds, final boolean fastStoreOnLastSelection) {
        promptForMultiListSelection(titleId, runAfterwards, onlyConcreteLists, Collections.emptySet(), currentListIds, ListNameMemento.EMPTY, fastStoreOnLastSelection);
    }

    public void promptForMultiListSelection(final int titleId, @NonNull final Action1<Set<Integer>> runAfterwards, final boolean onlyConcreteLists, final Set<Integer> exceptListIds, final Set<Integer> currentListIds, @NonNull final ListNameMemento listNameMemento, final boolean fastStoreOnLastSelection) {
        final Set<Integer> selectedListIds = new HashSet<>(fastStoreOnLastSelection ? Settings.getLastSelectedLists() : currentListIds);
        final List<AbstractList> lists = getMenuLists(onlyConcreteLists, exceptListIds, selectedListIds);
        final Set<AbstractList> selectedListSet =
                lists.stream().filter(s -> selectedListIds.contains(s.id)).collect(Collectors.toSet());

        final Set<Integer> lastSelectedLists = Settings.getLastSelectedLists();
        //Testing Java 8 Streaming Feature
        final Set<AbstractList> lastSelectedListSet =
                lists.stream().filter(s -> lastSelectedLists.contains(s.id)).collect(Collectors.toSet());

        // remove from selected which are not available anymore
        final Set<Integer> allListIds = new HashSet<>(lists.size());
        for (AbstractList list : lists) {
            allListIds.add(list.id);
        }
        selectedListIds.retainAll(allListIds);

        if (fastStoreOnLastSelection && !selectedListIds.isEmpty()) {
            runAfterwards.call(selectedListIds);
            return;
        }

        final SimpleDialog.ItemSelectModel<AbstractList> model = new SimpleDialog.ItemSelectModel<>();
        model.setButtonSelectionIsMandatory(true)
                .setSelectAction(TextParam.id(R.string.cache_list_select_last), () -> {
                    model.setSelectedItems(lastSelectedListSet);
                    configureListDisplay(model, Stream.concat(lastSelectedLists.stream(), selectedListIds.stream()).collect(Collectors.toSet()));
                    return lastSelectedListSet;
                })
                .setChoiceMode(SimpleItemListModel.ChoiceMode.MULTI_CHECKBOX)
                .setItems(lists)
                .setSelectedItems(selectedListSet);
        configureListDisplay(model, selectedListIds);

        SimpleDialog.of(activityRef.get()).setTitle(TextParam.id(titleId))
            .setNegativeButton(null)
            .selectMultiple(model, (selected) -> {
                selectedListIds.clear();
                for (AbstractList list : selected) {
                    selectedListIds.add(list.id);
                }
                if (selectedListIds.contains(PseudoList.NEW_LIST.id)) {
                    // create new list on the fly
                    promptForListCreation(listId -> {
                            selectedListIds.remove(PseudoList.NEW_LIST.id);
                            selectedListIds.add(listId);
                            Settings.setLastSelectedLists(selectedListIds);
                            runAfterwards.call(selectedListIds);
                        }, listNameMemento.getTerm()
                    );
                } else {
                    Settings.setLastSelectedLists(selectedListIds);
                    runAfterwards.call(selectedListIds);
                }
            }
        );
    }

    public void promptForListSelection(final int titleId, @NonNull final Action1<Integer> runAfterwards, final boolean onlyConcreteLists, final Set<Integer> exceptListIds, final int preselectedListId, @Nullable final ListNameMemento listNameMemento) {
        final List<AbstractList> lists = getMenuLists(onlyConcreteLists, exceptListIds, Collections.emptySet());
        final SimpleDialog.ItemSelectModel<AbstractList> model = new SimpleDialog.ItemSelectModel<>();
        model
            .setItems(lists)
            .setChoiceMode(SimpleItemListModel.ChoiceMode.SINGLE_PLAIN);
        if (preselectedListId >= 0) {
            final Optional<AbstractList> selected = lists.stream().filter(list -> list.id == preselectedListId).findFirst();
            if (selected.isPresent()) {
                model
                    .setScrollAnchor(selected.get())
                    .setSelectedItems(Collections.singleton(selected.get()))
                    .setChoiceMode(SimpleItemListModel.ChoiceMode.SINGLE_HIGHLIGHT);
            }
        }
        configureListDisplay(model, null);

        SimpleDialog.of(activityRef.get()).setTitle(titleId).selectSingle(model, item -> {
                    if (item == PseudoList.NEW_LIST) {
                        // create new list on the fly
                        promptForListCreation(runAfterwards, listNameMemento == null ? StringUtils.EMPTY : listNameMemento.getTerm());
                    } else {
                        runAfterwards.call(item.id);
                    }
                }
        );
    }

    private void configureListDisplay(final SimpleDialog.ItemSelectModel<AbstractList> model, final Set<Integer> selectedListIds) {

        // Display for normal items
        model.setDisplayMapper((item, itemGroup) -> {
            String title = item.getTitle();
            if (item instanceof StoredList) {
                final String parentTitle = itemGroup == null || itemGroup.getGroup() == null ? "" : itemGroup.getGroup().toString();
                if (title.startsWith(parentTitle + GROUP_SEPARATOR)) {
                    title = title.substring(parentTitle.length() + 1);
                }
                return TextParam.text(title + " [" + ((StoredList) item).getLastKnownNumberOfCaches() + "]");
            }
            return TextParam.text(item.getTitleAndCount());
        }, (item, itemGroup) -> item.getTitle(), null);
        model.setDisplayIconMapper((item) -> StoredListUserInterface.getImageForList(item, false));

        // GROUPING
        model.activateGrouping(item -> getGroupFromList(item, selectedListIds))
                .setGroupGroupMapper(StoredListUserInterface::getGroupFromGroup)
                .setItemGroupComparator(getGroupAwareListSorter(selectedListIds))
                .setGroupDisplayMapper(gi -> {
                    final String parentGroup = gi.getParent() == null || gi.getParent().getGroup() == null ? "" : gi.getParent().getGroup();
                    String title = gi.getGroup();
                    if (title.startsWith(parentGroup + GROUP_SEPARATOR)) {
                        title = title.substring(parentGroup.length() + 1);
                    }
                    return TextParam.text("**" + title + "** *(" + gi.getContainedItemCount() + ")*").setMarkdown(true);
                })
                .setGroupDisplayIconMapper(gi -> gi.getItems().isEmpty() ? null : getImageForList(gi.getItems().get(0), true))
                .setGroupPruner(gi -> gi.getSize() >= 2)
                .setReducedGroupSaver("storedlist", g -> g, g -> g);
    }

    private Comparator<Object> getGroupAwareListSorter(final Set<Integer> selectedIds) {
        final Collator collator = Collator.getInstance();
        return CommonUtils.getNullHandlingComparator((p1, p2) -> collator.compare(getSortString(p1, selectedIds), getSortString(p2, selectedIds)), true);
    }

    private String getSortString(final Object item, final Set<Integer> selectedIds) {
        //Stored list sorting:
        // A. If displayed: "Create new"
        // B. If displayed: "Stored",
        // C. If multiselect: preselected lists in alphabetic order (those are not grouped)
        // D. Grouped and ungrouped user lists w/o selected items (each level sorted alphabetically, groups and lists intermixed)
        // E. If displayed: "All"
        // F. If displayed: "History"

        if (item instanceof ItemGroup) {
            return "D-" + ((ItemGroup<?, ?>) item).getGroup().toString();
        }
        if (!(item instanceof AbstractList)) {
            //should never happen, just a safety guard
            return "X-" + item;
        }

        final AbstractList list = (AbstractList) item;

        if (list.id == PseudoList.NEW_LIST.id) {
          return "A";
        }
        if (list.id == StoredList.STANDARD_LIST_ID) {
            return "B";
        }
        if (list.id == PseudoList.ALL_LIST.id) {
            return "E";
        }
        if (list.id == PseudoList.HISTORY_LIST.id) {
            return "F";
        }
        if (selectedIds != null && selectedIds.contains(list.id)) {
            return "C-" + list.getTitle();
        }
        return "D-" + list.getTitle();
    }

    public static ImageParam getImageForList(final AbstractList item, final boolean isGroup) {
        if (item instanceof StoredList) {
            if (item.id == StoredList.STANDARD_LIST_ID) {
                return ImageParam.id(R.drawable.ic_menu_save);
            } else if (StringUtils.isNotBlank(((StoredList) item).emojiMarker)) {
                return ImageParam.emoji(((StoredList) item).emojiMarker, 30);
            }
        } else if (item instanceof PseudoList) {
            return ImageParam.id(((PseudoList) item).drawableId);
        }
        if (isGroup) {
            return ImageParam.id(R.drawable.downloader_folder);
        }
        return ImageParam.id(R.drawable.ic_menu_list);
    }

    private static String getGroupFromList(final AbstractList item, final Set<Integer> selectedIds) {
        //only stored lists can have groups
        if (!(item instanceof StoredList)) {
            return null;
        }
        // selected lists are not in a group
        if (selectedIds != null && selectedIds.contains(item.id)) {
            return null;
        }
        return getGroupFromGroup(item.getTitle());
    }

    private static String getGroupFromGroup(final String group) {
        if (group == null) {
            return null;
        }
        final int idx = group.lastIndexOf(GROUP_SEPARATOR);
        return idx <= 0 ? null : group.substring(0, idx);
    }

    public static List<AbstractList> getMenuLists(final boolean onlyConcreteLists, final int exceptListId) {
        return getMenuLists(onlyConcreteLists, Collections.singleton(exceptListId), Collections.emptySet());
    }

    private static List<AbstractList> getMenuLists(final boolean onlyConcreteLists, final Set<Integer> exceptListIds, final Set<Integer> selectedLists) {
        final List<AbstractList> lists = new ArrayList<>(ListCache.getAll());

        if (exceptListIds.contains(StoredList.STANDARD_LIST_ID)) {
            lists.remove(AbstractList.getListById(StoredList.STANDARD_LIST_ID));
        }

        for (final Integer exceptListId : exceptListIds) {
            if (exceptListId >= DataStore.customListIdOffset) {
                lists.remove(AbstractList.getListById(exceptListId));
            }
        }

        if (!onlyConcreteLists) {
            if (!exceptListIds.contains(PseudoList.ALL_LIST.id)) {
                lists.add(PseudoList.ALL_LIST);
            }
            if (!exceptListIds.contains(PseudoList.HISTORY_LIST.id)) {
                lists.add(PseudoList.HISTORY_LIST);
            }
        }
        if (!exceptListIds.contains(PseudoList.NEW_LIST.id)) {
            lists.add(0, PseudoList.NEW_LIST);
        }
        return lists;
    }

    public void promptForListCreation(@NonNull final Action1<Integer> onListReady, final String newListName) {
        final List<BiConsumer<String, String>> callbackRef = new ArrayList<>();
        callbackRef.add((listName, marker) -> {
            final Activity activity = activityRef.get();
            if (activity == null) {
                return;
            }
            final StoredList existing = AbstractList.getListByTitle(listName);
            if (existing != null) {
                SimpleDialog.of(activity).setTitle(R.string.list_already_exists_title)
                        .setMessage(R.string.list_already_exists_message, listName)
                        .confirm(
                            () -> onListReady.call(existing.id),
                            () -> handleListNameInput(listName, marker, R.string.list_dialog_create_title, R.string.list_dialog_create, callbackRef.get(0)));
                return;
            }
            final int newId = ListCache.create(listName, marker);
            if (newId >= DataStore.customListIdOffset) {
                onListReady.call(newId);
            } else {
                ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.list_dialog_create_err));
            }
        });
        handleListNameInput(newListName, EmojiUtils.NO_EMOJI, R.string.list_dialog_create_title, R.string.list_dialog_create, callbackRef.get(0));
    }

    private void handleListNameInput(final String defaultValue, @Nullable final String initialMarker, final int dialogTitle, final int buttonTitle, final BiConsumer<String, String> runnable) {
        final Activity activity = activityRef.get();
        if (activity == null) {
            return;
        }

        final String current = defaultValue != null ? defaultValue.substring(defaultValue.lastIndexOf(GROUP_SEPARATOR) + 1).trim() : "";
        final String oldPrefix = defaultValue != null ? defaultValue.substring(0, defaultValue.length() - current.length()) : "";
        final String oldPrefixWithoutSeparator = Strings.CS.endsWith(oldPrefix, GROUP_SEPARATOR)
                ? oldPrefix.substring(0, oldPrefix.length() - 1) : oldPrefix;

        final InputWithParentDialog.Options options = new InputWithParentDialog.Options()
                .setInitialName(current)
                .setInitialMarker(initialMarker)
                .setDefaultIconRes(R.drawable.ic_menu_list);
        if (defaultValue != null) {
            options.setInitialParent(oldPrefixWithoutSeparator);
            if (buttonTitle == R.string.list_dialog_create) {
                options.setRenameMode(false);
            }
        }

        InputWithParentDialog.of(activity)
                .setTitle(TextParam.id(dialogTitle))
                .setPositiveButton(TextParam.id(buttonTitle))
                .show(options, ListCache.getHierarchy(), runnable);
    }

    public void promptForListRename(final int listId, @NonNull final Runnable runAfterRename) {
        final StoredList list = (StoredList) AbstractList.getListById(listId);
        handleListNameInput(list.title, list.emojiMarker, R.string.list_dialog_rename_title, R.string.list_dialog_rename, (listName, marker) -> {
            ListCache.rename(listId, listName);
            ListCache.setEmoji(listId, marker);
            runAfterRename.run();
        });
    }

    public void promptForParentListRename(final int listId, final Runnable runAfterRename) {
        final Activity activity = activityRef.get();
        if (activity == null) {
            return;
        }

        final List<String> hierarchies = ListCache.getHierarchy();
        if (hierarchies.isEmpty()) {
            return;
        }

        if (StringUtils.isEmpty(hierarchies.get(0))) {
            hierarchies.remove(0);
        }

        final StoredList list = (StoredList) AbstractList.getListById(listId);
        final String parentName = StringUtils.defaultIfEmpty(getGroupFromList(list, null), hierarchies.get(0));

        final InputWithParentDialogBinding viewBinding = InputWithParentDialogBinding.inflate(LayoutInflater.from(activity));
        final AutoCompleteTextView fromView = viewBinding.inputParentView;
        final TextInputEditText toView = viewBinding.inputNameView;

        fromView.setInputType(InputType.TYPE_NULL);
        fromView.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, hierarchies));
        fromView.setText(parentName, false);

        viewBinding.inputNameLayout.setHint(activity.getString(R.string.rename_to));
        toView.setText(parentName);

        final SimpleDialog sd = SimpleDialog.of(activity)
                .setTitle(TextParam.id(R.string.list_menu_rename_parent_lists))
                .setCustomView(viewBinding);

        fromView.addTextChangedListener(ViewUtils.createSimpleWatcher(s -> {
            toView.setText(s);
            if (sd.getDialog() != null) {
                sd.getDialog().getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            }
        }));

        toView.addTextChangedListener(ViewUtils.createSimpleWatcher(s -> {
            if (sd.getDialog() != null) {
                sd.getDialog().getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(s.length() > 0 && !fromView.getText().toString().equals(s.toString()));
            }
        }));

        Keyboard.show(activity, toView);
        sd.confirm(() -> {
            final String from = fromView.getText().toString();
            final String to = InputWithParentDialog.composeWithParent("", ViewUtils.getEditableText(toView.getText()));
            if (!Strings.CS.equals(from, to)) {
                SimpleDialog.of(activity).setTitle(R.string.list_menu_rename_parent_lists).setMessage(TextParam.text(
                        LocalizationUtils.getString(R.string.list_confirm_rename, from, to, to.isEmpty() ? LocalizationUtils.getString(R.string.list_confirm_no_hierarchy) : ""))
                    ).confirm(() -> {
                        ListCache.renamePrefix(from + GROUP_SEPARATOR, to + (to.isEmpty() ? "" : GROUP_SEPARATOR));
                        runAfterRename.run();
                    });
            }
        });

        sd.getDialog().getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
    }
}
