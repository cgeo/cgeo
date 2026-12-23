package cgeo.geocaching.export;

import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.connector.gc.GCConnector;
import cgeo.geocaching.log.LogEntry;
import cgeo.geocaching.log.LogType;
import cgeo.geocaching.log.LogUtils;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.storage.ContentStorage;
import cgeo.geocaching.storage.Folder;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.SynchronizedDateFormat;

import android.net.Uri;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * Field Notes are simple plain text files, but poorly documented. Syntax:<br>
 *
 * <pre>
 * GCxxxxx,yyyy-mm-ddThh:mm:ssZ,Found it,"logtext"
 * </pre>
 *
 * The columns (cache code, date, log type, text) have a fixed meaning and order; the log type uses
 * the geocaching.com names. There is exactly ONE field notes file per export, and it is hybrid: it
 * holds the offline logs of all platforms (GC, OC, ...). Never split or filter it per platform.
 *
 * The file holds the records of all platforms. The records of geocaching.com come first, the
 * records of other platforms follow, each group in the order they were added: geocaching.com
 * rejects the whole file if its first record is not a GC code, but ignores records of other
 * platforms further down (see #14935). No record is left out.
 *
 * So a file without any GC record can never be accepted there: it is uploaded only to the sites
 * which hold at least one of its records ({@link #hasRecordFor}), always as the same whole file.
 */
class FieldNotes {

    private static final SynchronizedDateFormat FIELD_NOTE_DATE_FORMAT = new SynchronizedDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", TimeZone.getTimeZone("UTC"), Locale.US);

    private int size = 0;
    private final Set<String> geocodes = new LinkedHashSet<>();
    private final StringBuilder gcRecords = new StringBuilder();
    private final StringBuilder otherRecords = new StringBuilder();

    void add(final Geocache cache, final LogEntry log) {
        size++;
        geocodes.add(cache.getGeocode());
        final StringBuilder buffer = GCConnector.getInstance().canHandle(cache.getGeocode()) ? gcRecords : otherRecords;
        buffer.append(cache.getGeocode())
                .append(',')
                .append(FIELD_NOTE_DATE_FORMAT.format(new Date(log.date)))
                .append(',')
                .append(StringUtils.capitalize(log.logType.type))
                .append(",\"")
                .append(StringUtils.replaceChars(LogUtils.trimForPublishing(log.log), '"', '\''))
                .append("\"\n");
        if (log.reportProblem.logType != LogType.UNKNOWN) {
            add(cache, new LogEntry.Builder().setLog(LocalizationUtils.getString(log.reportProblem.textId)).setLogType(log.reportProblem.logType).setDate(log.date).build());
        }
    }

    public String getContent() {
        return gcRecords.toString() + otherRecords;
    }

    public Uri writeToFolder(final Folder folder, final String filename) {

        final Charset encoding = StandardCharsets.UTF_16LE;

        final String content = getContent();

        final Uri uri = ContentStorage.get().create(folder, filename);
        if (uri == null) {
            return null;
        }

        Writer writer = null;
        try {
            final OutputStream os = ContentStorage.get().openForWrite(uri);
            if (os == null) {
                return null;
            }

            writer = new OutputStreamWriter(os, encoding);
            IOUtils.write(content, writer);
            writer.flush();
        } catch (final IOException e) {
            Log.e("writing field notes failed", e);
            // delete partial file on error
            ContentStorage.get().delete(uri);

            return null;
        } finally {
            IOUtils.closeQuietly(writer);
        }

        return uri;
    }

    /**
     * whether at least one record belongs to the given site, i.e. whether uploading this file there makes sense
     */
    public boolean hasRecordFor(final IConnector connector) {
        for (final String geocode : geocodes) {
            if (connector.canHandle(geocode)) {
                return true;
            }
        }
        return false;
    }

    public int size() {
        return size;
    }

}
