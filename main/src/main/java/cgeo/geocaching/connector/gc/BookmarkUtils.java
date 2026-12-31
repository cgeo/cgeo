package cgeo.geocaching.connector.gc;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.capability.OnlineListCapability;
import cgeo.geocaching.connector.capability.OnlineListResult;
import cgeo.geocaching.list.PseudoList;
import cgeo.geocaching.models.GCList;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.SimpleItemListModel;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.TextUtils;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

public class BookmarkUtils {
    private static final String NEW_LIST_GUID = "FakeList";
    /** newer Android versions cut off longer toasts */
    private static final int MAX_TOAST_LINES = 2;

    private BookmarkUtils() {
        // this class shall not have instances
    }

    /**
     * Whether at least one of the caches can be added to an online list
     */
    public static boolean canUploadAny(@NonNull final Collection<Geocache> geocaches) {
        return ConnectorFactory.anyActiveConnectorSupportsOnlineLists() && geocaches.stream().anyMatch(cache -> getOnlineListConnector(cache) != null);
    }

    private static OnlineListCapability getOnlineListConnector(final Geocache cache) {
        final OnlineListCapability connector = ConnectorFactory.getConnectorAs(cache, OnlineListCapability.class);
        return connector != null && connector.isActive() && connector.canUseOnlineLists() ? connector : null;
    }

    public static void askAndUploadCachesToBookmarkList(final Context context, final List<Geocache> geocaches) {
        final List<OnlineListCapability> connectors = geocaches.stream().map(BookmarkUtils::getOnlineListConnector)
                .filter(connector -> connector != null).distinct().collect(Collectors.toList());
        if (connectors.isEmpty()) {
            return;
        }
        final ProgressDialog waitDialog = ProgressDialog.show(context, LocalizationUtils.getString(R.string.search_bookmark_list), LocalizationUtils.getString(R.string.search_bookmark_loading), true, true);
        waitDialog.setCancelable(true);
        loadAndAskForSelection(context, connectors, geocaches, waitDialog);
    }

    private static void loadAndAskForSelection(final Context context, final List<OnlineListCapability> connectors, final List<Geocache> geocaches, final ProgressDialog waitDialog) {
        final List<GCList> lists = new ArrayList<>();

        AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler, () -> {

            for (final OnlineListCapability connector : connectors) {
                // add "<create new list>" PseudoList
                lists.add(new GCList(connector.getName(), NEW_LIST_GUID, PseudoList.NEW_LIST.getTitleAndCount(), 0, false, 0, 0, false, null, null));

                final List<GCList> connectorLists = connector.getOnlineLists();
                if (connectorLists == null) {
                    ActivityMixin.showToast(context, connector.getName() + ": " + LocalizationUtils.getString(R.string.err_read_bookmark_list));
                    continue;
                }

                // bookmarks aren't sorted by the webAPI
                Collections.sort(connectorLists, (left, right) -> TextUtils.COLLATOR.compare(left.getName(), right.getName()));
                lists.addAll(connectorLists);
            }

        }, () -> {

            waitDialog.dismiss();

            final SimpleDialog.ItemSelectModel<GCList> model = new SimpleDialog.ItemSelectModel<>();
            model
                .setItems(lists)
                .setDisplayMapper((l) -> TextParam.text(l.getName() + (NEW_LIST_GUID.equals(l.getGuid()) ? "" : " (" + l.getCaches() + ")")))
                .setDisabledItems(lists.stream().filter(l -> l.getCaches() >= getMaxCaches(l)).collect(Collectors.toSet()))
                .setChoiceMode(SimpleItemListModel.ChoiceMode.SINGLE_PLAIN);
            if (connectors.size() > 1) {
                model.activateGrouping(GCList::getConnectorName);
            }

            SimpleDialog.ofContext(context).setTitle(R.string.search_bookmark_select)
                    .selectSingle(model, l -> {
                        final OnlineListCapability connector = l.getOnlineListConnector();
                        if (connector == null) {
                            return;
                        }
                        // a list takes the caches of its own platform only
                        final List<Geocache> ownCaches = geocaches.stream().filter(cache -> connector.equals(getOnlineListConnector(cache))).collect(Collectors.toList());
                        final int skipped = geocaches.size() - ownCaches.size();
                        if (ownCaches.size() > (getMaxCaches(l) - l.getCaches())) {
                            SimpleDialog.ofContext(context).setTitle(R.string.err_bookmark_list_overfull).setMessage(R.string.err_bookmark_list_overfull_description).confirm(() -> processSelection(context, connector, ownCaches, skipped, l));
                        } else {
                            processSelection(context, connector, ownCaches, skipped, l);
                        }
                    });

        });
    }

    private static int getMaxCaches(final GCList list) {
        final OnlineListCapability connector = list.getOnlineListConnector();
        return connector == null ? 0 : connector.getOnlineListMaxCaches();
    }

    private static void processSelection(final Context context, final OnlineListCapability connector, final List<Geocache> ownCaches, final int skipped, final GCList selection) {
        if (selection.getGuid().equals(NEW_LIST_GUID)) {
            SimpleDialog.ofContext(context).setTitle(R.string.search_bookmark_new).input(null,
                    name -> AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
                        final OnlineListResult created = connector.createOnlineList(name, ownCaches);
                        if (!created.isSuccess() || created.getListId() == null) {
                            showToast(context, LocalizationUtils.getString(R.string.search_bookmark_create_new_failed), created.getErrorMessage());
                            return;
                        }
                        addCaches(context, connector, created.getListId(), ownCaches, skipped);
                    }));
        } else {
            AndroidRxUtils.networkScheduler.scheduleDirect(() -> addCaches(context, connector, selection.getGuid(), ownCaches, skipped));
        }
    }

    @WorkerThread
    private static void addCaches(final Context context, final OnlineListCapability connector, final String listId, final List<Geocache> ownCaches, final int skipped) {
        final OnlineListResult result = connector.addToOnlineList(listId, ownCaches);
        final List<String> details = new ArrayList<>();
        if (result.hasCounts()) {
            details.add(LocalizationUtils.getPlural(R.plurals.search_bookmark_added_caches, result.getAdded()));
            if (result.getAlreadyOnList() > 0) {
                details.add(LocalizationUtils.getPlural(R.plurals.search_bookmark_already_on_list, result.getAlreadyOnList()));
            }
            if (result.getRejected() > 0) {
                details.add(LocalizationUtils.getPlural(R.plurals.search_bookmark_rejected_caches, result.getRejected()));
            }
        } else if (result.isSuccess()) {
            details.add(LocalizationUtils.getString(R.string.search_bookmark_adding_caches_success));
        }
        if (skipped > 0) {
            details.add(LocalizationUtils.getPlural(R.plurals.search_bookmark_skipped_caches, skipped));
        }
        if (StringUtils.isNotBlank(result.getErrorMessage())) {
            details.add(result.getErrorMessage());
        }
        if (!result.isSuccess()) {
            details.add(0, LocalizationUtils.getString(R.string.search_bookmark_adding_caches_failed));
        }
        final String message = StringUtils.join(details, "\n");
        if (details.size() <= MAX_TOAST_LINES) {
            ActivityMixin.showToast(context, message);
        } else {
            AndroidRxUtils.runOnUi(() -> showDialog(context, message));
        }
    }

    private static void showDialog(final Context context, final String message) {
        if (context instanceof Activity && (((Activity) context).isFinishing() || ((Activity) context).isDestroyed())) {
            return;
        }
        SimpleDialog.ofContext(context).setTitle(R.string.search_bookmark_list).setMessage(TextParam.text(message)).show();
    }

    private static void showToast(final Context context, final String message, final String details) {
        ActivityMixin.showToast(context, StringUtils.isBlank(details) ? message : message + "\n" + details);
    }
}
