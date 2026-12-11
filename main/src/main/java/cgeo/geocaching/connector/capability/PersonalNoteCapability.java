package cgeo.geocaching.connector.capability;

import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.Image;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.File;

/**
 * Connector can take a personal note for each cache on its website.
 */
public interface PersonalNoteCapability extends IConnector {

    /**
     * Whether or not the connector supports adding a note to a specific cache. In most cases the argument will not be
     * relevant.
     */
    boolean canAddPersonalNote(@NonNull Geocache cache);

    /**
     * Upload personal note (already stored as member of the cache) to the connector website.
     *
     * @return success
     */
    boolean uploadPersonalNote(@NonNull Geocache cache);

    /**
     * Returns the maximum number of characters allowed in personal notes.
     *
     * @return max number of characters
     */
    int getPersonalNoteMaxChars();

    /**
     * Whether images can be attached to the personal note of this cache on the connector website.
     */
    default boolean canAddPersonalNoteImages(@NonNull final Geocache cache) {
        return false;
    }

    /**
     * Attaches an image to the personal note of the cache on the connector website.
     *
     * @return the attached image as stored on the website, or null on failure
     */
    @Nullable
    @WorkerThread
    default Image addPersonalNoteImage(@NonNull final Geocache cache, @NonNull final File imageFile) {
        return null;
    }

    /**
     * Removes an image (identified by its service image id) from the personal note of the cache on the connector website.
     *
     * @return success
     */
    @WorkerThread
    default boolean deletePersonalNoteImage(@NonNull final Geocache cache, @NonNull final Image image) {
        return false;
    }

}
