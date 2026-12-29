package cgeo.geocaching.ui;

import cgeo.geocaching.R;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.bettercacher.BetterCacherConnector;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.GeopointFormatter;
import cgeo.geocaching.location.Units;
import cgeo.geocaching.log.LogEntry;
import cgeo.geocaching.log.LogType;
import cgeo.geocaching.log.LogUtils;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.ICoordinate;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.models.bettercacher.Category;
import cgeo.geocaching.models.bettercacher.Tier;
import cgeo.geocaching.network.HtmlImage;
import cgeo.geocaching.network.SmileyImage;
import cgeo.geocaching.sensors.LocationDataProvider;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.ui.dialog.ContextMenuDialog;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.CacheUtils;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.ShareUtils;
import cgeo.geocaching.utils.html.UnknownTagsHandler;
import static cgeo.geocaching.utils.Formatter.SEPARATOR;
import static cgeo.geocaching.utils.MapMarkerUtils.createDTRatingMarker;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;
import static android.view.View.GONE;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.text.HtmlCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;

public final class CacheDetailsCreator {
    private final Activity activity;
    private final ViewGroup parentView;
    private final Resources res;

    /**
     * Immutable pair holder for name value line views.
     */
    public static final class NameValueLine {
        public final View layout;
        public final TextView valueView;

        NameValueLine(final View layout, final TextView value) {
            this.layout = layout;
            this.valueView = value;
        }
    }

    public CacheDetailsCreator(final Activity activity, final ViewGroup parentView) {
        this.activity = activity;
        this.res = activity.getResources();
        this.parentView = parentView;
        parentView.removeAllViews();
    }

    /**
     * Create a "name: value" line.
     *
     * @param nameId the resource of the name field
     * @param value  the initial value
     * @return a pair made of the whole "name: value" line (to be able to hide it for example) and of the value (to update it)
     */
    public NameValueLine add(final int nameId, final CharSequence value) {
        final NameValueLine nameValue = createNameValueLine(nameId);
        nameValue.valueView.setText(value);
        return nameValue;
    }

    /**
     * Create a "name: value" line with html content.
     *
     * @param nameId  the resource of the name field
     * @param value   the initial value
     * @param geocode the geocode for image getter
     * @return a pair made of the whole "name: value" line (to be able to hide it for example) and of the value (to update it)
     */
    public NameValueLine addHtml(final int nameId, final CharSequence value, final String geocode) {
        final NameValueLine nameValue = createNameValueLine(nameId);
        final TextView valueView = nameValue.valueView;
        valueView.setText(HtmlCompat.fromHtml(value.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY, new SmileyImage(geocode, valueView), new UnknownTagsHandler()), TextView.BufferType.SPANNABLE);
        return nameValue;
    }

    public void addWideHtml(final int nameId, final CharSequence value, final String geocode) {
        final NameValueLine nameValue = createNameValueLine(nameId);
        nameValue.layout.findViewById(R.id.name).setVisibility(GONE);
        final TextView valueView = nameValue.valueView;
        final String label = nameId > 0 ? LocalizationUtils.getString(nameId) + ": " : "";
        valueView.setText(HtmlCompat.fromHtml(label + value.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY, new HtmlImage(geocode, true, false, valueView, false), new UnknownTagsHandler()), TextView.BufferType.SPANNABLE);
    }

    @NonNull
    private NameValueLine createNameValueLine(final int nameId) {
        final View layout = activity.getLayoutInflater().inflate(R.layout.cache_information_item, parentView, false);
        final TextView nameView = layout.findViewById(R.id.name);
        if (nameId > 0) {
            nameView.setText(LocalizationUtils.getString(nameId));
        }
        final TextView valueView = layout.findViewById(R.id.value);
        parentView.addView(layout);
        return new NameValueLine(layout, valueView);
    }

    @NonNull
    private LinearLayout createNameLinearLayoutLine(final int nameId) {
        final View layout = activity.getLayoutInflater().inflate(R.layout.cache_information_item, parentView, false);
        parentView.addView(layout);
        final TextView nameView = layout.findViewById(R.id.name);
        nameView.setText(LocalizationUtils.getString(nameId));
        layout.findViewById(R.id.value).setVisibility(GONE);
        layout.findViewById(R.id.addition).setVisibility(GONE);
        return layout.findViewById(R.id.linearlayout);
    }

    public View addStars(final int nameId, final float value) {
        return addStars(nameId, value, 5);
    }

    private View addStars(final int nameId, final float value, final int max) {
        final View layout = activity.getLayoutInflater().inflate(R.layout.cache_information_item, parentView, false);
        final TextView nameView = layout.findViewById(R.id.name);
        final TextView valueView = layout.findViewById(R.id.value);

        nameView.setText(LocalizationUtils.getString(nameId));
        valueView.setText(String.format(Locale.getDefault(), LocalizationUtils.getString(R.string.cache_rating_of_new), value, max));

        final RatingBar layoutStars = layout.findViewById(R.id.stars);
        layoutStars.setNumStars(max);
        layoutStars.setRating(value);
        layoutStars.setVisibility(View.VISIBLE);

        parentView.addView(layout);
        return layout;
    }

    public void addCacheState(final Geocache cache) {
        final List<String> states = new ArrayList<>(5);
        String date = formatDate(cache.getVisitedDate());
        if (cache.hasLogOffline()) {
            // use the date of the saved log itself, a refresh may have set the visited date to an older online log (#13975)
            final LogEntry offlineLog = cache.getOfflineLog();
            states.add(LocalizationUtils.getString(R.string.cache_status_offline_log) + (offlineLog != null ? formatDate(offlineLog.date) : date));
            // reset the found date, to avoid showing it twice
            date = "";
        }
        if (cache.isFound()) {
            states.add(LocalizationUtils.getString(cache.isEventCache() ? R.string.cache_status_attended : R.string.cache_status_found) + date);
        } else if (cache.isDNF()) {
            states.add(LocalizationUtils.getString(R.string.cache_not_status_found) + date);
        }
        if (cache.isEventCache() && states.isEmpty()) {
            for (final LogEntry log : cache.getLogs()) {
                if (log.logType == LogType.WILL_ATTEND && LogUtils.isOwnLog(log, cache)) {
                    states.add(LogType.WILL_ATTEND.getL10n());
                }
            }
        }
        if (cache.isArchived()) {
            states.add(LocalizationUtils.getString(R.string.cache_status_archived));
        }
        if (cache.isUnpublished()) {
            states.add(LocalizationUtils.getString(R.string.cache_status_unpublished));
        } else if (cache.isDisabled()) {
            states.add(LocalizationUtils.getString(R.string.cache_status_disabled));
        }
        if (cache.isPremiumMembersOnly()) {
            states.add(LocalizationUtils.getString(R.string.cache_status_premium));
        }
        if (!states.isEmpty()) {
            add(R.string.cache_status, StringUtils.join(states, ", "));
        }
    }

    private static String formatDate(final long date) {
        return date != 0 ? " (" + Formatter.formatShortDate(date) + ")" : "";
    }

    private static Float distanceNonBlocking(final ICoordinate target) {
        if (target.getCoords() == null) {
            return null;
        }
        return LocationDataProvider.getInstance().currentGeo().getCoords().distanceTo(target);
    }

    @SuppressLint("SetTextI18n")
    public void addRating(final Geocache cache) {
        if (cache.getRating() > 0) {
            final View itemLayout = addStars(R.string.cache_rating, cache.getRating());
            if (cache.getVotes() > 0) {
                final TextView itemAddition = itemLayout.findViewById(R.id.addition);
                itemAddition.setText(" (" + cache.getVotes() + ')');
                itemAddition.setVisibility(View.VISIBLE);
            }
        }
    }

    public void addSize(final Geocache cache) {
        if (cache.showSize()) {
            add(R.string.cache_size, cache.getSize().getL10n());
        }
    }

    public void addAlcMode(final Geocache cache) {
        Log.d("_AL add mode to view: " + cache.isLinearAlc());
        if (cache.isLinearAlc()) {
            add(R.string.cache_mode, LocalizationUtils.getString(R.string.cache_mode_linear));
        } else {
            add(R.string.cache_mode, LocalizationUtils.getString(R.string.cache_mode_random));
        }
    }

    public void addDifficulty(final Geocache cache) {
        if (cache.getDifficulty() > 0) {
            addStars(R.string.cache_difficulty, cache.getDifficulty());
        }
    }

    public void addTerrain(final Geocache cache) {
        if (cache.getTerrain() > 0) {
            addStars(R.string.cache_terrain, cache.getTerrain(), ConnectorFactory.getConnector(cache).getMaxTerrain());
        }
    }

    public void addDifficultyTerrain(final Geocache cache) {
        final Context context = parentView.getContext();

        final View layout = activity.getLayoutInflater().inflate(R.layout.cache_information_item, parentView, false);
        layout.findViewById(R.id.addition).setVisibility(GONE);
        parentView.addView(layout);

        final TextView nameView = layout.findViewById(R.id.name);
        nameView.setText(R.string.cache_difficulty_terrain);

        final TextView valueView = layout.findViewById(R.id.value);
        final StringBuilder sb = new StringBuilder();
        if (cache.getDifficulty() > 0) {
            sb.append("D ").append(cache.getDifficulty());
        }
        if (cache.getTerrain() > 0) {
            sb.append(sb.length() > 0 ? SEPARATOR : "").append("T ").append(cache.getTerrain());
        }
        valueView.setText(sb);

        final LinearLayout linearLayout = layout.findViewById(R.id.linearlayout);

        final ImageView catIcon = new ImageView(context);
        catIcon.setBackground(createDTRatingMarker(res, cache.supportsDifficultyTerrain(), cache.getDifficulty(), cache.getTerrain(), 1.47f)); // 1.47 = scaling factor required to make D/T marker the same size as log smileys
        linearLayout.addView(catIcon);
    }

    public void addBetterCacher(final Geocache cache) {
        if (Settings.isBetterCacherConnectorActive() && Tier.isValid(cache.getTier())) {
            final Context context = parentView.getContext();

            final View layout = activity.getLayoutInflater().inflate(R.layout.cache_information_item, parentView, false);
            layout.findViewById(R.id.addition).setVisibility(GONE);
            parentView.addView(layout);

            final TextView nameView = layout.findViewById(R.id.name);
            nameView.setText(R.string.cache_bettercacher);

            final TextView valueView = layout.findViewById(R.id.value);
            valueView.setText(cache.getTier().getI18nText());

            final LinearLayout linearLayout = layout.findViewById(R.id.linearlayout);

            final int iconHeight = (int) (context.getResources().getDimensionPixelSize(R.dimen.textSize_detailsPrimary) * 1.2);

            if (!cache.getCategories().isEmpty()) {
                final LinearLayout.LayoutParams lpCategory = new LinearLayout.LayoutParams(iconHeight, iconHeight);
                lpCategory.setMargins(8, 0, 0, 0);
                for (Category category : cache.getCategories()) {
                    final ImageView catIcon = new ImageView(context);
                    catIcon.setLayoutParams(lpCategory);
                    catIcon.setBackgroundResource(category.getIconId());
                    catIcon.setOnClickListener(v -> openBetterCacherMenu(v, cache));
                    linearLayout.addView(catIcon);
                }
            }
            valueView.setOnClickListener(v -> openBetterCacherMenu(v, cache));
        }
    }

    private static void openBetterCacherMenu(final View v, final Geocache cache) {
        final Context context = v.getContext();
        final Resources res = v.getResources();

        final ContextMenuDialog dialog = new ContextMenuDialog((Activity) context);
        dialog.setTitle(LocalizationUtils.getString(R.string.cache_bettercacher));
        dialog.addItem(cache.getTier().getI18nText() + ": " + cache.getTier().getI18nDescription(), cache.getTier().getIconId());
        for (Category category : cache.getCategories()) {
            dialog.addItem(category.getI18nText() + ": " + category.getI18nDescription(), category.getIconId());
        }
        dialog.addItem(R.string.cache_bettercacher_open, R.drawable.bettercacher_icon, e -> ShareUtils.openUrl(context, BetterCacherConnector.INSTANCE.getCacheUrl(cache)));
        dialog.show();
    }

    public TextView addDistance(final Geocache cache, final TextView cacheDistanceView) {
        Float distance = distanceNonBlocking(cache);
        if (distance == null && cache.getDistance() != null) {
            distance = cache.getDistance();
        }
        String text = "--";
        if (distance != null) {
            text = Units.getDistanceFromKilometers(distance);
        } else if (cacheDistanceView != null) {
            // if there is already a distance in cacheDistance, use it instead of resetting to default.
            // this prevents displaying "--" while waiting for a new position update (See bug #1468)
            text = cacheDistanceView.getText().toString();
        }
        return add(R.string.cache_distance, text).valueView;
    }

    public TextView addDistance(final Waypoint wpt, final TextView waypointDistanceView) {
        final Float distance = distanceNonBlocking(wpt);
        String text = "--";
        if (distance != null) {
            text = Units.getDistanceFromKilometers(distance);
        } else if (waypointDistanceView != null) {
            // if there is already a distance in waypointDistance, use it instead of resetting to default.
            // this prevents displaying "--" while waiting for a new position update (See bug #1468)
            text = waypointDistanceView.getText().toString();
        }
        return add(R.string.cache_distance, text).valueView;
    }

    /**
     * Add coordinates line with default format.
     * <p>
     * <strong>API Note:</strong> Return type changed from TextView to CoordinatesFormatSwitcher
     * to support format persistence (see issue #17418). Existing callers that don't use the
     * return value are unaffected.
     *
     * @param coords the coordinates to display
     * @return the CoordinatesFormatSwitcher instance, or null if coords is null
     */
    public CoordinatesFormatSwitcher addCoordinates(@Nullable final Geopoint coords) {
        return addCoordinates(coords, 0);
    }

    /**
     * Add coordinates line with specified format position.
     *
     * @param coords the coordinates to display
     * @param formatPosition the initial format position (negative values default to 0; non-negative values are normalized to valid range using modulo)
     * @return the CoordinatesFormatSwitcher instance, or null if coords is null
     */
    public CoordinatesFormatSwitcher addCoordinates(@Nullable final Geopoint coords, final int formatPosition) {
        if (coords == null) {
            return null;
        }
        final TextView valueView = add(R.string.cache_coordinates, coords.toString()).valueView;
        final CoordinatesFormatSwitcher switcher = new CoordinatesFormatSwitcher();
        switcher.setView(valueView).setCoordinate(coords).setPosition(formatPosition);
        CacheDetailsCreator.addShareAction(activity, valueView, s -> GeopointFormatter.reformatForClipboard(s).toString());
        return switcher;
    }


    public void addEventDate(@NonNull final Geocache cache) {
        if (!cache.isEventCache()) {
            return;
        }
        addHiddenDate(cache);
    }

    public TextView addHiddenDate(@NonNull final Geocache cache) {
        final String dateString = Formatter.formatHiddenDate(cache);
        if (StringUtils.isEmpty(dateString)) {
            return null;
        }
        final TextView view = add(cache.isEventCache() ? R.string.cache_event : R.string.cache_hidden, dateString).valueView;
        view.setId(R.id.date);
        return view;
    }

    public void addLatestLogs(final Geocache cache) {
        final List<LogEntry> logs = cache.getLogs();
        if (logs.isEmpty()) {
            return;
        }

        final Context context = parentView.getContext();
        final LinearLayout markers = createNameLinearLayoutLine(R.string.cache_latest_logs);

        final int smileySize = (int) (context.getResources().getDimensionPixelSize(R.dimen.textSize_detailsPrimary) * 1.2);
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(smileySize, smileySize);
        lp.setMargins(0, 0, 5, 0);

        int i = 0;
        while (i < logs.size() && markers.getChildCount() < 8) {
            final int marker = logs.get(i++).logType.getLogOverlay();
            final ImageView logIcon = new ImageView(context);
            logIcon.setLayoutParams(lp);
            logIcon.setBackgroundResource(marker);
            markers.addView(logIcon);
        }

        final Integer healthScore = cache.getHealthScore();
        if (healthScore != null && healthScore != Geocache.HEALTH_SCORE_UNKNOWN) {
            final LinearLayout.LayoutParams lpp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, smileySize);
            lpp.setMargins(ViewUtils.dpToPixel(10), 0, 5, 0);
            final TextView tv = ViewUtils.createTextItem(context, R.style.text_label, TextParam.text("(" + healthScore + " %)"));
            tv.setLayoutParams(lpp);
            tv.setOnClickListener(v -> SimpleDialog.ofContext(context)
                .setTitle(TextParam.id(R.string.log_health_score_explanation_title))
                .setMessage(TextParam.text(CacheUtils.getLogHealthScoreExplanationAsMarkDown()).setMarkdown(true))
                .show());
            markers.addView(tv);
        }
    }

    public void addShareAction(final TextView view) {
        addShareAction(activity, view, s -> s);
    }

    public static void addShareAction(final Context context, final TextView view) {
        addShareAction(context, view, s -> s);
    }

    public static void addShareAction(final Context context, final TextView view, final androidx.arch.core.util.Function<String, String> formatter) {
        view.setOnLongClickListener(v -> {
            ShareUtils.sharePlainText(context, formatter.apply(view.getText().toString()));
            return true;
        });
    }

}
