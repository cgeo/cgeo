package cgeo.geocaching.brouter;

import cgeo.geocaching.storage.ContentStorage;
import cgeo.geocaching.storage.FileByteReader;
import cgeo.geocaching.storage.PersistableFolder;
import cgeo.geocaching.utils.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import btools.mapaccess.SegmentProvider;
import btools.util.RandomAccessInput;
import org.apache.commons.io.IOUtils;

/**
 * Gives BRouter access to the routing tiles stored in c:geo's routing tiles folder
 */
public final class SafSegmentProvider implements SegmentProvider {

    public static final SafSegmentProvider INSTANCE = new SafSegmentProvider();

    private static final long CACHE_DURATION_MS = 60000;

    // looking up files is expensive with SAF, therefore remember the results (including missing files) for a short time
    private final Map<String, CacheEntry> fileInfoCache = new ConcurrentHashMap<>();

    private static final class CacheEntry {
        @Nullable
        private final ContentStorage.FileInformation fileInfo;
        private final long timestamp = System.currentTimeMillis();

        CacheEntry(@Nullable final ContentStorage.FileInformation fileInfo) {
            this.fileInfo = fileInfo;
        }
    }

    private SafSegmentProvider() {
        // singleton
    }

    /** c:geo does not support a secondary tile folder, therefore the second parameter is ignored */
    @Override
    @Nullable
    public RandomAccessInput openSegment(@NonNull final String fileName, final boolean forceSecondary) {
        final ContentStorage.FileInformation fi = getFileInfo(fileName);
        if (fi == null || fi.isDirectory) {
            return null;
        }
        final InputStream is = ContentStorage.get().openForRead(fi.uri);
        if (is instanceof FileInputStream) {
            return new FileByteReader((FileInputStream) is);
        }
        Log.w("Problem opening tile file " + fi + ", is = " + is);
        IOUtils.closeQuietly(is);
        return null;
    }

    @Nullable
    private ContentStorage.FileInformation getFileInfo(final String fileName) {
        final CacheEntry cached = fileInfoCache.get(fileName);
        if (cached != null && System.currentTimeMillis() - cached.timestamp < CACHE_DURATION_MS) {
            return cached.fileInfo;
        }
        final ContentStorage.FileInformation fi = ContentStorage.get().getFileInfo(PersistableFolder.ROUTING_TILES.getFolder(), fileName);
        fileInfoCache.put(fileName, new CacheEntry(fi));
        return fi;
    }
}
