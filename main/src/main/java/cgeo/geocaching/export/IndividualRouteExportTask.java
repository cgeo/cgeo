package cgeo.geocaching.export;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.models.RouteSegment;
import cgeo.geocaching.storage.ContentStorage;
import cgeo.geocaching.storage.PersistableFolder;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.CalendarUtils;
import cgeo.geocaching.utils.FileUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.ShareUtils;
import cgeo.geocaching.utils.UriUtils;
import cgeo.geocaching.utils.workertask.ProgressDialogFeature;
import cgeo.geocaching.utils.workertask.WorkerTask;
import cgeo.geocaching.utils.xml.XmlUtils;

import android.app.Activity;
import android.net.Uri;
import android.util.Xml;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.function.Consumer;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.xmlpull.v1.XmlSerializer;

/**
 * Exports an individual route as a GPX route or track using a {@link WorkerTask}, so a running export survives
 * configuration changes (e.g. rotation) of the activity which started it.
 * <br>
 * Activities which want to start an individual route export must call {@link #attach(ComponentActivity)} once
 * per instance, before they are started (e.g. in onCreate).
 */
public final class IndividualRouteExportTask {

    private static final String TASK_ID = "individualroute-export";

    private static final String PREFIX_GPX = "";
    private static final String NS_GPX = "http://www.topografix.com/GPX/1/1";
    private static final String GPX_SCHEMA = NS_GPX + "/gpx.xsd";

    private static final String PREFIX_XSI = "xsi";
    private static final String NS_XSI = "http://www.w3.org/2001/XMLSchema-instance";

    /** Parameters of one export run */
    static class Input {
        @NonNull private final RouteSegment[] route;
        @NonNull private final String filename;
        private final boolean exportAsTrack;

        Input(@NonNull final RouteSegment[] route, @NonNull final String filename, final boolean exportAsTrack) {
            this.route = route;
            this.filename = filename;
            this.exportAsTrack = exportAsTrack;
        }

        @NonNull
        @Override
        public String toString() {
            return filename + "(" + route.length + " segments, exportAsTrack=" + exportAsTrack + ")";
        }
    }

    /** Progress of one export run: number of exported segments and total number of segments */
    private static class ExportProgress {
        private final int exported;
        private final int total;

        private ExportProgress(final int exported, final int total) {
            this.exported = exported;
            this.total = total;
        }
    }

    private IndividualRouteExportTask() {
        // utility class
    }

    /**
     * Attaches the individual route export task to the given activity: shows progress and handles the result while
     * the activity is active.
     */
    public static void attach(@NonNull final ComponentActivity activity) {
        WorkerTask.<Input, ExportProgress, Uri>of(
                TASK_ID,
                (input, progress, cancelFlag) -> export(input, progress),
                AndroidRxUtils.computationScheduler)
            .addFeature(ProgressDialogFeature.<ExportProgress>of(activity)
                .setTitle(LocalizationUtils.getString(R.string.export_individualroute_title))
                .setMessageMapper(p -> p.exported + " / " + p.total)
                .setProgressParameter(p -> p.total, p -> p.exported))
            .observeResult(activity, uri -> onExportFinished(activity, uri), error -> onExportFailed(activity));
    }

    /**
     * Starts an individual route export. If the activity did not call {@link #attach(ComponentActivity)},
     * the export runs in background without progress dialog and result message.
     */
    static void start(@NonNull final Activity activity, @NonNull final Input input) {
        final WorkerTask<Input, ExportProgress, Uri> task = WorkerTask.get(TASK_ID);
        if (task != null) {
            task.start(input);
            return;
        }
        Log.w("IndividualRouteExportTask: activity did not attach to export task, exporting without feedback: " + activity.getClass().getName());
        AndroidRxUtils.computationScheduler.scheduleDirect(() -> export(input, null));
    }

    /**
     * Writes the GPX file synchronously.
     *
     * @return the Uri of the written file, or null if the export failed
     */
    @WorkerThread
    @Nullable
    private static Uri export(@NonNull final Input input, @Nullable final Consumer<ExportProgress> progress) {
        final Uri uri = ContentStorage.get().create(PersistableFolder.GPX, input.filename);
        if (uri == null) {
            return null;
        }
        final boolean exportAsTrack = input.exportAsTrack;
        final XmlSerializer gpx = Xml.newSerializer();
        Writer writer = null;
        try {
            final OutputStream os = ContentStorage.get().openForWrite(uri);
            if (os == null) {
                return null;
            }
            writer = new BufferedWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8));

            final int total = input.route.length;
            int countExported = 0;
            gpx.setOutput(writer);
            gpx.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true);

            gpx.startDocument(StandardCharsets.UTF_8.name(), true);
            gpx.setPrefix(PREFIX_GPX, NS_GPX);
            gpx.setPrefix(PREFIX_XSI, NS_XSI);

            gpx.startTag(NS_GPX, "gpx");
            gpx.attribute("", "version", "1.1");
            gpx.attribute("", "creator", "c:geo - http://www.cgeo.org/");
            gpx.attribute(NS_XSI, "schemaLocation", NS_GPX + " " + GPX_SCHEMA);

            final String timeInfo = CalendarUtils.formatDateTime("yyyy-MM-dd") + "T" + CalendarUtils.formatDateTime("hh:mm:ss") + "Z";
            // the file's name is the route's name, so it comes back when the file is loaded again; taken from the file
            // actually created, which may differ from the chosen one (e.g. "foo (1).gpx" if "foo.gpx" already exists)
            final String createdName = ContentStorage.get().getName(uri);
            final String name = Strings.CI.removeEnd(StringUtils.isNotBlank(createdName) ? createdName : input.filename, FileUtils.GPX_FILE_EXTENSION);

            gpx.startTag(NS_GPX, "metadata");
            XmlUtils.simpleText(gpx, NS_GPX, "name", name);
            XmlUtils.simpleText(gpx, NS_GPX, "time", timeInfo);
            gpx.endTag(NS_GPX, "metadata");

            for (RouteSegment loc : input.route) {
                exportPoint(gpx, "wpt", loc.getItem().getPoint(), loc.getItem().getIdentifier());
            }

            gpx.startTag(NS_GPX, exportAsTrack ? "trk" : "rte");
            XmlUtils.simpleText(gpx, NS_GPX, "name", name);
            if (exportAsTrack) {
                gpx.startTag(null, "trkseg");
            }
            for (RouteSegment loc : input.route) {
                final String segmentName = loc.getItem().getIdentifier();
                if (exportAsTrack) {
                    final ArrayList<Geopoint> points = loc.getPoints();
                    // trkseg does not have a name entity, so we put the name into the last trkpt
                    final int size = points.size();
                    int current = 1;
                    for (Geopoint point : points) {
                        exportPoint(gpx, "trkpt", point, current < size ? null : segmentName);
                        current++;
                    }
                } else {
                    exportPoint(gpx, "rtept", loc.getPoint(), segmentName);
                }
                countExported++;
                if (progress != null) {
                    progress.accept(new ExportProgress(countExported, total));
                }
            }
            if (exportAsTrack) {
                gpx.endTag(null, "trkseg");
            }
            gpx.endTag(NS_GPX, exportAsTrack ? "trk" : "rte");
            gpx.endTag(NS_GPX, "gpx");
            gpx.endDocument();
            gpx.flush();
        } catch (final IOException e) {
            Log.w("Could not write route to uri '" + uri + "'", e);
            // delete partial GPX file on error
            ContentStorage.get().delete(uri);
            return null;
        } finally {
            IOUtils.closeQuietly(writer);
        }
        return uri;
    }

    private static void exportPoint(final XmlSerializer gpx, final String tag, final Geopoint point, @Nullable final String name) throws IOException {
        gpx.startTag(null, tag);
        gpx.attribute(null, "lat", String.valueOf(point.getLatitude()));
        gpx.attribute(null, "lon", String.valueOf(point.getLongitude()));
        if (name != null) {
            XmlUtils.simpleText(gpx, null, "name", name);
        }
        gpx.endTag(null, tag);
    }

    private static void onExportFinished(@NonNull final Activity activity, @Nullable final Uri exportUri) {
        if (exportUri == null) {
            onExportFailed(activity);
            return;
        }
        ShareUtils.shareOrDismissDialog(activity, exportUri, ShareUtils.TYPE_XML, R.string.export, LocalizationUtils.getString(R.string.export_individualroute_success, UriUtils.toUserDisplayableString(exportUri)));
    }

    private static void onExportFailed(@NonNull final Activity activity) {
        ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.export_failed));
    }
}
