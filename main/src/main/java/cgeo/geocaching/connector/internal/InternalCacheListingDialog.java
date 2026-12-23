package cgeo.geocaching.connector.internal;

import cgeo.geocaching.R;
import cgeo.geocaching.databinding.InternalCacheListingDialogBinding;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.enumerations.CacheType;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.storage.extension.InternalCacheListing;
import cgeo.geocaching.ui.DateTimeEditor;
import cgeo.geocaching.ui.TextSpinner;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.functions.Action1;

import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;

/**
 * Edits what a geocaching platform needs to create a cache from a user-defined cache: intended cache type,
 * size, difficulty, terrain, hidden date, short description, hint and log password. Name, description,
 * coordinates and waypoints come from the user-defined cache itself.
 */
public final class InternalCacheListingDialog {

    /** Cache types a platform can create (no GC-only or event-series types). */
    static final List<CacheType> TYPES = Arrays.asList(CacheType.TRADITIONAL, CacheType.MULTI, CacheType.MYSTERY,
            CacheType.LETTERBOX, CacheType.WHERIGO, CacheType.VIRTUAL, CacheType.WEBCAM, CacheType.EARTH, CacheType.EVENT);
    static final List<CacheSize> SIZES = Arrays.asList(CacheSize.NANO, CacheSize.MICRO, CacheSize.SMALL, CacheSize.REGULAR,
            CacheSize.LARGE, CacheSize.VERY_LARGE, CacheSize.OTHER, CacheSize.VIRTUAL);
    static final List<Float> RATINGS = Arrays.asList(1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 5f);

    private InternalCacheListingDialog() {
        // utility class
    }

    /** Shows the dialog for a user-defined cache; onSaved gets the cache after its details were stored. */
    public static void show(@NonNull final AppCompatActivity activity, @NonNull final Geocache cache, @NonNull final Action1<Geocache> onSaved) {
        final InternalCacheListingDialogBinding binding = InternalCacheListingDialogBinding.inflate(LayoutInflater.from(activity));
        final InternalCacheListing listing = InternalCacheListing.get(cache.getGeocode());

        final TextSpinner<CacheType> type = new TextSpinner<CacheType>()
                .setValues(withUnset(TYPES))
                .setTextDialogTitle(LocalizationUtils.getString(R.string.internal_cache_listing_type))
                .setDisplayMapperPure(CacheType::getL10n)
                .setTextView(binding.type);
        type.set(listing.intendedType);
        labelIfUnset(type, binding.type, R.string.internal_cache_listing_type);
        final TextSpinner<CacheSize> size = new TextSpinner<CacheSize>()
                .setValues(withUnset(SIZES))
                .setTextDialogTitle(LocalizationUtils.getString(R.string.internal_cache_listing_size))
                .setDisplayMapperPure(CacheSize::getL10n)
                .setTextView(binding.size);
        size.set(SIZES.contains(cache.getSize()) ? cache.getSize() : null);
        labelIfUnset(size, binding.size, R.string.internal_cache_listing_size);
        final TextSpinner<Float> difficulty = rating(binding.difficulty, R.string.internal_cache_listing_difficulty, "D", cache.getDifficulty());
        final TextSpinner<Float> terrain = rating(binding.terrain, R.string.internal_cache_listing_terrain, "T", cache.getTerrain());

        final DateTimeEditor hidden = new DateTimeEditor().init(binding.hidden, null, null, activity.getSupportFragmentManager());
        hidden.setDate(cache.getHiddenDate() != null ? cache.getHiddenDate() : new Date());

        binding.shortDescription.setText(StringUtils.defaultString(cache.getShortDescription()));
        binding.hint.setText(StringUtils.defaultString(cache.getHint()));
        binding.logPassword.setText(listing.logPassword);

        Dialogs.newBuilder(activity)
                .setTitle(R.string.internal_cache_listing)
                .setView(binding.getRoot())
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    cache.setSize(size.get() == null ? CacheSize.NOT_CHOSEN : size.get());
                    cache.setDifficulty(difficulty.get() == null ? 0 : difficulty.get());
                    cache.setTerrain(terrain.get() == null ? 0 : terrain.get());
                    cache.setHidden(hidden.getDate());
                    cache.setShortDescription(text(binding.shortDescription.getText()));
                    cache.setHint(text(binding.hint.getText()));
                    InternalCacheListing.set(cache.getGeocode(), type.get(), text(binding.logPassword.getText()));
                    onSaved.call(cache);
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.cancel())
                .show();
    }

    @NonNull
    private static TextSpinner<Float> rating(@NonNull final android.widget.TextView view, final int title, @NonNull final String prefix, final float value) {
        final TextSpinner<Float> spinner = new TextSpinner<Float>()
                .setValues(withUnset(RATINGS))
                .setTextDialogTitle(LocalizationUtils.getString(title))
                .setDisplayMapperPure(r -> prefix + " " + format(r))
                .setTextView(view);
        spinner.set(RATINGS.contains(value) ? value : null);
        labelIfUnset(spinner, view, title);
        return spinner;
    }

    /** The choices with "not chosen" (null, shown as "--") first, so nothing is picked for the user. */
    @NonNull
    private static <T> List<T> withUnset(@NonNull final List<T> values) {
        final List<T> result = new ArrayList<>();
        result.add(null);
        result.addAll(values);
        return result;
    }

    /** Until a value is chosen, the button shows what it is for. */
    private static void labelIfUnset(@NonNull final TextSpinner<?> spinner, @NonNull final android.widget.TextView view, final int label) {
        if (spinner.get() == null) {
            view.setText(LocalizationUtils.getString(label) + " ▼");
        }
    }

    @NonNull
    static String format(final float rating) {
        return rating == Math.floor(rating) ? String.valueOf((int) rating) : String.format(Locale.US, "%.1f", rating);
    }

    @NonNull
    private static String text(final CharSequence text) {
        return text == null ? "" : text.toString().trim();
    }
}
