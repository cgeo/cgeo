package cgeo.geocaching.log;

import cgeo.geocaching.R;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.ILoggingManager;
import cgeo.geocaching.connector.oc.OCApiConnector;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;

import android.app.Activity;
import android.content.DialogInterface;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public final class LoggingUI {
    public static final int REQUEST_CODE_LOG = 1001;

    private LoggingUI() {
        // utility class
    }

    public static class LogTypeEntry {
        private final LogType logType;
        private final SpecialLogType specialLogType;
        private final boolean isActive;

        public LogTypeEntry(final LogType logType, final SpecialLogType specialLogType, final boolean isActive) {
            this.logType = logType;
            this.specialLogType = specialLogType;
            this.isActive = isActive;
        }

        @Override
        @NonNull
        public String toString() {
            if (logType == null) {
                return specialLogType.getL10n();
            }

            String text = logType.getL10n();

            if (isActive) {
                text += " ✓";
            }

            return text;
        }
    }

    private enum SpecialLogType {
        LOG_CACHE(R.string.cache_menu_visit),
        CLEAR_LOG(R.string.log_clear),
        TEMPLATES(R.string.log_templates);

        private final int stringId;

        SpecialLogType(final int stringId) {
            this.stringId = stringId;
        }

        public String getL10n() {
            return LocalizationUtils.getString(stringId);
        }
    }

    public static boolean isMenuItemSelected(final MenuItem item) {
        final int itemId = item.getItemId();
        return itemId == R.id.menu_log_visit || itemId == R.id.menu_log_visit_offline;
    }

    public static boolean onMenuItemSelected(final MenuItem item, final Activity activity, @NonNull final Geocache cache, final DialogInterface.OnDismissListener listener) {
        final int itemId = item.getItemId();
        if (itemId == R.id.menu_log_visit) {
            cache.logVisitForResult(activity, REQUEST_CODE_LOG);
        } else if (itemId == R.id.menu_log_visit_offline) {
            showOfflineMenu(cache, activity, listener);
        } else {
            return false;
        }
        return true;
    }

    private static void showOfflineMenu(final Geocache cache, final Activity activity, final DialogInterface.OnDismissListener listener) {
        // For OC caches, the static log-type list is a superset — the OKAPI server is the source of
        // truth. If we haven't fetched submittable logtypes yet, do so before opening the menu so
        // that entries the server won't accept (e.g. OWNER_MAINTENANCE on OC.de) don't show up.
        if (cache.getSubmittableLogTypes() == null && ConnectorFactory.getConnector(cache) instanceof OCApiConnector) {
            AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
                try {
                    cache.getLoggingManager().getLogContextInfo(null);
                } catch (final Exception e) {
                    Log.d("LoggingUI.showOfflineMenu: prefetch of submittable logtypes failed: " + e);
                }
                AndroidRxUtils.runOnUi(() -> doShowOfflineMenu(cache, activity, listener));
            });
            return;
        }
        doShowOfflineMenu(cache, activity, listener);
    }

    private static void doShowOfflineMenu(final Geocache cache, final Activity activity, final DialogInterface.OnDismissListener listener) {
        final List<LogType> offlineLogTypes = cache.getPossibleOfflineLogTypes();
        final LogType currentLogType = getQuickOfflineLogType(DataStore.loadLogOffline(cache.getGeocode()), offlineLogTypes);

        final ArrayList<LogTypeEntry> list = new ArrayList<>();
        for (final LogType logType : offlineLogTypes) {
            list.add(new LogTypeEntry(logType, null, logType == currentLogType));
        }
        if (cache.hasLogOffline()) {
            list.add(new LogTypeEntry(null, SpecialLogType.CLEAR_LOG, false));
        }
        list.add(new LogTypeEntry(null, SpecialLogType.LOG_CACHE, false));
        if (!Settings.getLogTemplates().isEmpty() && offlineLogTypes.contains(LogType.FOUND_IT)) {
            list.add(1, new LogTypeEntry(null, SpecialLogType.TEMPLATES, false));
        }

        final AlertDialog.Builder builder = Dialogs.newBuilder(activity);
        builder.setTitle(R.string.cache_menu_visit_offline);

        final ArrayAdapter<LogTypeEntry> adapter = new ArrayAdapter<>(activity, android.R.layout.select_dialog_item, list);

        builder.setAdapter(adapter, (dialog, item) -> {
            final LogTypeEntry logTypeEntry = adapter.getItem(item);
            if (logTypeEntry.logType == null) {
                switch (logTypeEntry.specialLogType) {
                    case LOG_CACHE:
                        cache.logVisit(activity);
                        break;

                    case CLEAR_LOG:
                        cache.clearOfflineLog(activity);
                        break;

                    case TEMPLATES:
                        showOfflineTemplateMenu(cache, activity, listener);
                        break;
                }
            } else {
                final List<LogType> onlineLogTypes = cache.getPossibleLogTypes();
                final ILoggingManager loggingManager = cache.getLoggingManager();
                final ReportProblemType reportProblem = loggingManager.getDefaultReportProblemType(logTypeEntry.logType);
                final LogType logType;
                if (!onlineLogTypes.contains(logTypeEntry.logType)) {
                    logType = LogType.NOTE;
                } else {
                    logType = logTypeEntry.logType;
                }
                cache.logOffline(activity, logType, reportProblem);
            }
            dialog.dismiss();
        });

        final AlertDialog alertDialog = builder.create();
        alertDialog.setOnDismissListener(listener);
        alertDialog.show();
    }

    /**
     * Get the log type of the quick offline log menu matching the given offline log.
     * NM/NA logs are stored as NOTE with a report problem, so map them back to their menu entry, if available.
     */
    @Nullable
    private static LogType getQuickOfflineLogType(@Nullable final LogEntry offlineLog, @NonNull final List<LogType> logTypes) {
        if (offlineLog == null) {
            return null;
        }
        if (offlineLog.logType == LogType.NOTE && offlineLog.reportProblem != ReportProblemType.NO_PROBLEM) {
            final LogType problemLogType = offlineLog.reportProblem == ReportProblemType.ARCHIVE ? LogType.NEEDS_ARCHIVE : LogType.NEEDS_MAINTENANCE;
            if (logTypes.contains(problemLogType)) {
                return problemLogType;
            }
        }
        return offlineLog.logType;
    }

    private static void showOfflineTemplateMenu(final Geocache cache, final Activity activity, final DialogInterface.OnDismissListener listener) {
        final List<Settings.PrefLogTemplate> templates = Settings.getLogTemplates();

        final AlertDialog.Builder builder = Dialogs.newBuilder(activity);
        builder.setTitle(R.string.log_templates);

        final ArrayAdapter<Settings.PrefLogTemplate> adapter = new ArrayAdapter<>(activity, android.R.layout.select_dialog_item, templates);

        builder.setAdapter(adapter, (dialog, item) -> {
            final Settings.PrefLogTemplate logTemplate = adapter.getItem(item);
            cache.logOffline(activity, new OfflineLogEntry.Builder()
                    .setLog(LogTemplateProvider.applyTemplates(logTemplate.getText(), new LogTemplateProvider.LogContext(cache, null, true)))
                    .setDate(Calendar.getInstance().getTimeInMillis())
                    .setLogType(LogType.FOUND_IT)
                    .build()
            );
            dialog.dismiss();
        });

        final AlertDialog alertDialog = builder.create();
        alertDialog.setOnDismissListener(listener);
        alertDialog.show();
    }

    public static void onPrepareOptionsMenu(final Menu menu, final Geocache cache) {
        if (cache == null) {
            return;
        }

        final boolean supportsLogging = cache.supportsLogging();
        final boolean isOfflineLogging = Settings.getLogOffline();
        menu.findItem(R.id.menu_log_visit).setVisible(supportsLogging && !isOfflineLogging);
        menu.findItem(R.id.menu_log_visit_offline).setVisible(supportsLogging && isOfflineLogging);
    }

    public static void addMenuItems(final Activity activity, final Menu menu, final Geocache cache) {
        activity.getMenuInflater().inflate(R.menu.logging_ui, menu);
        onPrepareOptionsMenu(menu, cache);
    }
}
