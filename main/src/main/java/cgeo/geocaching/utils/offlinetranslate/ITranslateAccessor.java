package cgeo.geocaching.utils.offlinetranslate;


import androidx.annotation.Nullable;

import java.util.Set;
import java.util.function.Consumer;

import io.reactivex.rxjava3.core.Scheduler;

public interface ITranslateAccessor {

    void setCallbackScheduler(Scheduler scheduler);

    String fromLanguageTag(String tag);

    Set<String> getSupportedLanguages();

    void getAvailableLanguages(Consumer<Set<String>> onSuccess, Consumer<Exception> onError);

    void downloadLanguage(String language, Runnable onSuccess, Consumer<Exception> onError);

    /** like {@link #downloadLanguage(String, Runnable, Consumer)}, additionally reporting download progress to {@code listener} */
    default void downloadLanguage(final String language, @Nullable final ITranslateDownloadListener listener, final Runnable onSuccess, final Consumer<Exception> onError) {
        downloadLanguage(language, onSuccess, onError);
    }

    void deleteLanguage(String language, Runnable onSuccess, Consumer<Exception> onError);

    void guessLanguage(String source, Consumer<String> onSuccess, Consumer<Exception> onError);

    ITranslatorImpl getTranslator(String sourceLanguage, String targetLanguage);

    void getTranslatorWithDownload(String sourceLanguage, String targetLanguage, Consumer<ITranslatorImpl> onSuccess, Consumer<Exception> onError);

    /** like {@link #getTranslatorWithDownload(String, String, Consumer, Consumer)}, additionally reporting download progress to {@code listener} */
    default void getTranslatorWithDownload(final String sourceLanguage, final String targetLanguage, @Nullable final ITranslateDownloadListener listener, final Consumer<ITranslatorImpl> onSuccess, final Consumer<Exception> onError) {
        getTranslatorWithDownload(sourceLanguage, targetLanguage, onSuccess, onError);
    }

    /**
     * Releases the memory used by loaded translation models. To be called when memory runs low, may be called from any
     * thread. Existing translators stay usable: models are loaded again as soon as they are needed.
     */
    default void releaseModels() {
        // nothing to release by default
    }

}
