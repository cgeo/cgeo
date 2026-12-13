package cgeo.geocaching.utils.offlinetranslate;

import java.util.List;

/**
 * Receives progress information while language models are downloaded.
 * Methods are called on the download thread, not on the UI thread.
 * None of them is called if all needed models are already present on the device.
 */
public interface ITranslateDownloadListener {

    /** a download is about to start: {@code languages} are the languages whose models are missing */
    void onDownloadStarted(List<String> languages, int totalFiles);

    /** download of a single file starts. {@code filesDone} files out of {@code totalFiles} are already finished */
    void onFileStarted(int filesDone, int totalFiles, String fileName);

    /** all missing models were downloaded successfully */
    void onDownloadFinished();

    /** download failed */
    void onDownloadFailed(Exception exception);
}
