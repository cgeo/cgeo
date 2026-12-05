package cgeo.geocaching.ui.notifications;

import cgeo.geocaching.R;
import cgeo.geocaching.utils.LocalizationUtils;

import android.app.NotificationChannel;
import android.content.Context;

import androidx.annotation.StringRes;
import androidx.core.app.NotificationManagerCompat;

public enum NotificationChannels {
    // do not change channel enum names, as the channel id's are depending on it which would lead to duplicated channels in the android settings
    PROXIMITY_NOTIFICATION(R.string.notification_channel_proximity_name, R.string.notification_channel_proximity_description, NotificationManagerCompat.IMPORTANCE_HIGH),
    FOREGROUND_SERVICE_NOTIFICATION(R.string.notification_channel_foreground_name, R.string.notification_channel_foreground_description, NotificationManagerCompat.IMPORTANCE_LOW),
    DOWNLOADER_RESULT_NOTIFICATION(R.string.notification_channel_downloader_name, R.string.notification_channel_downloader_description, NotificationManagerCompat.IMPORTANCE_HIGH),
    CACHES_DOWNLOADED_NOTIFICATION(R.string.notification_channel_cache_download_name, R.string.notification_channel_cache_download_description, NotificationManagerCompat.IMPORTANCE_DEFAULT),
    WHERIGO_NOTIFICATION(R.string.wherigo, R.string.notification_channel_cache_download_description, NotificationManagerCompat.IMPORTANCE_DEFAULT),
    LOG_RESULT_NOTIFICATION(R.string.notification_channel_log_name, R.string.notification_channel_log_description, NotificationManagerCompat.IMPORTANCE_DEFAULT),
    TRANSLATION_MODEL_DOWNLOAD_NOTIFICATION(R.string.notification_channel_translation_model_name, R.string.notification_channel_translation_model_description, NotificationManagerCompat.IMPORTANCE_LOW);

    public final int channelDisplayableTitle;
    public final int channelDisplayableDescription;
    public final int channelImportance;

    NotificationChannels(final @StringRes int channelTitle, final @StringRes int channelDescription, final int channelImportance) {
        this.channelDisplayableTitle = channelTitle;
        this.channelDisplayableDescription = channelDescription;
        this.channelImportance = channelImportance;
    }

    public static void createNotificationChannels(final Context context) {
        final NotificationManagerCompat manager = Notifications.getNotificationManager(context);

        for (NotificationChannels channel : NotificationChannels.values()) {
            final NotificationChannel notificationChannel = new NotificationChannel(
                    channel.name(),
                    LocalizationUtils.getString(channel.channelDisplayableTitle),
                    channel.channelImportance
            );
            notificationChannel.setDescription(LocalizationUtils.getString(channel.channelDisplayableDescription));
            manager.createNotificationChannel(notificationChannel);
        }
    }
}
