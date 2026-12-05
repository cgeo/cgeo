package cgeo.geocaching.utils.offlinetranslate;

import cgeo.geocaching.R;
import cgeo.geocaching.network.Network;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.ui.notifications.NotificationChannels;
import cgeo.geocaching.ui.notifications.Notifications;
import cgeo.geocaching.utils.LocalizationUtils;

import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

/**
 * Shows the progress of a translation model download as notification,
 * which turns into a success or error message once the download has finished.
 * Each instance uses its own notification id and is meant for a single download operation.
 */
public class TranslationModelDownloadNotification implements ITranslateDownloadListener {

    /** minimum time between two progress updates. Android drops notification updates which arrive too often */
    private static final long MIN_UPDATE_INTERVAL_MS = 500;

    private final int notificationId = Settings.getUniqueNotificationId();
    private List<String> languages = Collections.emptyList();
    private long lastUpdate = 0;

    @Override
    public synchronized void onDownloadStarted(final List<String> languages, final int totalFiles) {
        this.languages = languages;
        sendProgress(0, totalFiles, null);
    }

    @Override
    public synchronized void onFileStarted(final int filesDone, final int totalFiles, final String fileName) {
        final long now = SystemClock.elapsedRealtime();
        if (now - lastUpdate < MIN_UPDATE_INTERVAL_MS) {
            return;
        }
        sendProgress(filesDone, totalFiles, fileName);
    }

    @Override
    public synchronized void onDownloadFinished() {
        sendResult(LocalizationUtils.getString(R.string.translator_model_download_success, getLanguagesString()));
    }

    @Override
    public synchronized void onDownloadFailed(final Exception exception) {
        sendResult(LocalizationUtils.getString(R.string.translator_model_download_error, getLanguagesString(), getErrorReason(exception)));
    }

    private void sendProgress(final int filesDone, final int totalFiles, final String fileName) {
        lastUpdate = SystemClock.elapsedRealtime();
        final String remaining = LocalizationUtils.getPlural(R.plurals.translator_model_download_progress_remaining, totalFiles - filesDone, totalFiles);
        final NotificationCompat.Builder builder = Notifications.createNotification(null, NotificationChannels.TRANSLATION_MODEL_DOWNLOAD_NOTIFICATION,
                        LocalizationUtils.getString(R.string.translator_model_download_progress_title, getLanguagesString()))
                .setContentText(remaining)
                .setProgress(totalFiles, filesDone, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true);
        if (StringUtils.isNotBlank(fileName)) {
            builder.setStyle(new NotificationCompat.BigTextStyle().bigText(remaining + "\n" + fileName));
        }
        Notifications.send(null, notificationId, builder, false);
    }

    private void sendResult(final String text) {
        Notifications.send(null, notificationId, Notifications.createTextContentNotification(null, NotificationChannels.TRANSLATION_MODEL_DOWNLOAD_NOTIFICATION, R.string.translator_model_download_select, text)
                .setOngoing(false)
                .setAutoCancel(true));
    }

    @NonNull
    private String getLanguagesString() {
        return languages.stream().map(lng -> LocalizationUtils.getLocaleDisplayName(lng, true, true)).collect(Collectors.joining(", "));
    }

    @NonNull
    private static String getErrorReason(final Exception exception) {
        if (!Network.isConnected()) {
            return LocalizationUtils.getString(R.string.translator_model_download_error_no_network);
        }
        if (exception == null) {
            return "-";
        }
        return StringUtils.defaultIfBlank(exception.getMessage(), exception.getClass().getSimpleName());
    }
}
