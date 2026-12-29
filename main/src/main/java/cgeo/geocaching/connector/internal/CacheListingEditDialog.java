package cgeo.geocaching.connector.internal;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.connector.capability.CacheCreationCapability;
import cgeo.geocaching.databinding.InternalCacheListingDialogBinding;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.TextSpinner;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.html.HtmlUtils;

import android.app.ProgressDialog;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Objects;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;

/**
 * The owner changes the listing of their own cache on its platform (name, size, difficulty, terrain, texts, log
 * password) and, while it is unpublished, can publish it with the same request. Only what was changed is sent;
 * afterwards the cache is reloaded from the platform.
 */
public final class CacheListingEditDialog {

    private CacheListingEditDialog() {
        // utility class
    }

    /** The platform on which the user can change this cache's listing, or null. */
    @Nullable
    public static CacheCreationCapability getPlatform(@Nullable final Geocache cache) {
        if (cache == null) {
            return null;
        }
        final IConnector connector = ConnectorFactory.getConnector(cache);
        return connector instanceof CacheCreationCapability && ((CacheCreationCapability) connector).canEditCache(cache)
                ? (CacheCreationCapability) connector : null;
    }

    /**
     * Loads the listing's texts from the platform and shows the dialog; onDone runs after the platform accepted the
     * change, to reload the cache.
     */
    public static void show(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final Runnable onDone) {
        final CacheCreationCapability platform = getPlatform(cache);
        if (platform == null) {
            return;
        }
        final ProgressDialog progress = ProgressDialog.show(activity, LocalizationUtils.getString(R.string.cache_listing_edit_title, platform.getName()),
                LocalizationUtils.getString(R.string.cache_listing_edit_loading), true, false);
        AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler, () -> Optional.ofNullable(platform.loadListingTexts(cache.getGeocode())), texts -> {
            progress.dismiss();
            if (!texts.isPresent()) {
                ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.cache_listing_edit_not_loaded));
                return;
            }
            show(activity, cache, platform, texts.get(), onDone);
        });
    }

    private static void show(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final CacheCreationCapability platform,
                             @NonNull final CacheCreationCapability.ListingTexts texts, @NonNull final Runnable onDone) {
        final InternalCacheListingDialogBinding binding = InternalCacheListingDialogBinding.inflate(LayoutInflater.from(activity));
        binding.info.setVisibility(View.GONE);
        binding.type.setVisibility(View.GONE);
        binding.hidden.setVisibility(View.GONE);
        binding.nameLayout.setVisibility(View.VISIBLE);
        binding.descriptionLayout.setVisibility(View.VISIBLE);
        binding.logPasswordLayout.setHint(LocalizationUtils.getString(R.string.cache_listing_edit_log_password));

        final Texts before = new Texts(texts.name.trim(), texts.shortDescription.trim(), plain(texts.description), texts.hint.trim());
        binding.name.setText(before.name);
        binding.shortDescription.setText(before.shortDescription);
        binding.description.setText(before.description);
        binding.hint.setText(before.hint);

        final TextSpinner<CacheSize> size = new TextSpinner<CacheSize>()
                .setValues(InternalCacheListingDialog.withUnset(InternalCacheListingDialog.SIZES))
                .setTextDialogTitle(LocalizationUtils.getString(R.string.internal_cache_listing_size))
                .setDisplayMapperPure(CacheSize::getL10n)
                .setTextView(binding.size);
        size.set(InternalCacheListingDialog.SIZES.contains(cache.getSize()) ? cache.getSize() : null);
        InternalCacheListingDialog.labelIfUnset(size, binding.size, R.string.internal_cache_listing_size);
        final TextSpinner<Float> difficulty = InternalCacheListingDialog.rating(binding.difficulty, R.string.internal_cache_listing_difficulty, "D", cache.getDifficulty());
        final TextSpinner<Float> terrain = InternalCacheListingDialog.rating(binding.terrain, R.string.internal_cache_listing_terrain, "T", cache.getTerrain());

        final AlertDialog.Builder builder = Dialogs.newBuilder(activity);
        builder.setTitle(LocalizationUtils.getString(R.string.cache_listing_edit_title, platform.getName()))
                .setView(binding.getRoot())
                .setPositiveButton(R.string.cache_listing_edit_save, (dialog, which) ->
                        send(activity, cache, platform, change(binding, cache, before, texts.language, size, difficulty, terrain), onDone))
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.cancel());
        if (cache.isUnpublished()) {
            builder.setNeutralButton(R.string.cache_listing_edit_publish, null);
        }
        final AlertDialog editor = builder.show();
        if (cache.isUnpublished()) {
            // set here, so that the editor stays open (with what was typed) if the confirmation is cancelled
            editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                final CacheCreationCapability.ListingChange change = change(binding, cache, before, texts.language, size, difficulty, terrain);
                change.publishNow = true;
                SimpleDialog.of(activity).setTitle(R.string.cache_listing_edit_publish)
                        .setMessage(R.string.cache_listing_edit_publish_question, cache.getGeocode())
                        .setPositiveButton(TextParam.id(R.string.cache_listing_edit_publish))
                        .confirm(() -> {
                            editor.dismiss();
                            send(activity, cache, platform, change, onDone);
                        });
            });
        }
    }

    /** The texts of a listing as the dialog shows them (plain text). */
    static final class Texts {
        @NonNull final String name;
        @NonNull final String shortDescription;
        @NonNull final String description;
        @NonNull final String hint;

        Texts(@NonNull final String name, @NonNull final String shortDescription, @NonNull final String description, @NonNull final String hint) {
            this.name = name;
            this.shortDescription = shortDescription;
            this.description = description;
            this.hint = hint;
        }
    }

    @NonNull
    private static CacheCreationCapability.ListingChange change(@NonNull final InternalCacheListingDialogBinding binding, @NonNull final Geocache cache,
                                                                @NonNull final Texts before, @NonNull final String language, @NonNull final TextSpinner<CacheSize> size,
                                                                @NonNull final TextSpinner<Float> difficulty, @NonNull final TextSpinner<Float> terrain) {
        final Texts now = new Texts(InternalCacheListingDialog.text(binding.name.getText()), InternalCacheListingDialog.text(binding.shortDescription.getText()),
                InternalCacheListingDialog.text(binding.description.getText()), InternalCacheListingDialog.text(binding.hint.getText()));
        final CacheCreationCapability.ListingChange change = change(cache, before, now, size.get(), difficulty.get(), terrain.get(),
                InternalCacheListingDialog.text(binding.logPassword.getText()));
        change.language = language;
        return change;
    }

    /**
     * What differs from what the dialog started with. Unset choices (null) and choices equal to the cache's values
     * change nothing; an empty log password leaves the password as it is.
     */
    @NonNull
    @SuppressWarnings("PMD.ExcessiveParameterList")
    static CacheCreationCapability.ListingChange change(@NonNull final Geocache cache, @NonNull final Texts before, @NonNull final Texts now,
                                                       @Nullable final CacheSize size, @Nullable final Float difficulty, @Nullable final Float terrain,
                                                       @NonNull final String logPassword) {
        final CacheCreationCapability.ListingChange change = new CacheCreationCapability.ListingChange();
        change.name = changed(now.name, before.name);
        change.shortDescription = changed(now.shortDescription, before.shortDescription);
        change.description = changed(now.description, before.description);
        change.hint = changed(now.hint, before.hint);
        change.logPassword = logPassword.isEmpty() ? null : logPassword;
        if (size != null && size != cache.getSize()) {
            change.size = size;
        }
        if (difficulty != null && !Objects.equals(difficulty, cache.getDifficulty())) {
            change.difficulty = difficulty;
        }
        if (terrain != null && !Objects.equals(terrain, cache.getTerrain())) {
            change.terrain = terrain;
        }
        return change;
    }

    private static void send(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final CacheCreationCapability platform,
                             @NonNull final CacheCreationCapability.ListingChange change, @NonNull final Runnable onDone) {
        if (change.isEmpty()) {
            ActivityMixin.showToast(activity, LocalizationUtils.getString(R.string.cache_listing_edit_unchanged));
            return;
        }
        final ProgressDialog progress = ProgressDialog.show(activity, LocalizationUtils.getString(R.string.cache_listing_edit_title, platform.getName()),
                LocalizationUtils.getString(R.string.cache_listing_edit_progress), true, false);
        AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler, () -> platform.updateCache(cache.getGeocode(), change), result -> {
            progress.dismiss();
            if (!result.isCreated()) {
                SimpleDialog.of(activity).setTitle(R.string.cache_listing_edit_title, platform.getName())
                        .setMessage(R.string.cache_listing_edit_failed, result.error).show();
                return;
            }
            ActivityMixin.showToast(activity, LocalizationUtils.getString(change.publishNow ? R.string.cache_listing_edit_published : R.string.cache_listing_edit_saved));
            onDone.run();
        });
    }

    @Nullable
    private static String changed(@NonNull final String now, @NonNull final String before) {
        return now.equals(before) ? null : now;
    }

    /** The platform's description (HTML of paragraphs and line breaks) as plain text: paragraphs as blank lines. */
    @NonNull
    private static String plain(@Nullable final String html) {
        return StringUtils.isBlank(html) ? "" : HtmlUtils.extractText(html).trim();
    }
}
