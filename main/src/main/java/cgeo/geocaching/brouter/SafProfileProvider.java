package cgeo.geocaching.brouter;

import cgeo.geocaching.storage.ContentStorage;
import cgeo.geocaching.storage.PersistableFolder;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import btools.expressions.ProfileProvider;

/**
 * Gives BRouter access to the routing profiles and lookup table stored in c:geo's routing folder.
 * <br>
 * Needs to be a singleton, as BRouter uses the provider as part of the key for its profile cache.
 */
public final class SafProfileProvider implements ProfileProvider {

    public static final SafProfileProvider INSTANCE = new SafProfileProvider();

    // BRouter checks the timestamp for each request, but opens the files (several times) only if they have changed.
    // Remember the file information of the last check to avoid repeated (expensive) lookups.
    private final Map<String, ContentStorage.FileInformation> lastFileInfo = new ConcurrentHashMap<>();

    private SafProfileProvider() {
        // singleton
    }

    @Override
    @Nullable
    public InputStream open(@NonNull final String fileName) {
        final ContentStorage.FileInformation known = lastFileInfo.get(fileName);
        final ContentStorage.FileInformation fi = known != null ? known : updateFileInfo(fileName);
        return fi == null ? null : ContentStorage.get().openForRead(fi.uri);
    }

    @Override
    public long lastModified(@NonNull final String fileName) {
        final ContentStorage.FileInformation fi = updateFileInfo(fileName);
        return fi == null ? 0 : fi.lastModified;
    }

    @Nullable
    private ContentStorage.FileInformation updateFileInfo(final String fileName) {
        final ContentStorage.FileInformation fi = ContentStorage.get().getFileInfo(PersistableFolder.ROUTING_BASE.getFolder(), fileName);
        if (fi == null || fi.isDirectory) {
            lastFileInfo.remove(fileName);
            return null;
        }
        lastFileInfo.put(fileName, fi);
        return fi;
    }
}
