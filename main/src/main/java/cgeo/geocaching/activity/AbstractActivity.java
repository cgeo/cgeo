package cgeo.geocaching.activity;

import cgeo.geocaching.R;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.models.CalculatedCoordinate;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.ActionBarUtils;
import cgeo.geocaching.utils.EditUtils;
import cgeo.geocaching.utils.LifecycleAwareBroadcastReceiver;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.TextUtils;
import cgeo.geocaching.utils.formulas.FormulaUtils;
import cgeo.geocaching.utils.html.HtmlUtils;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.AndroidRuntimeException;
import android.util.Pair;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.widget.EditText;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.viewbinding.ViewBinding;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.disposables.Disposable;

public abstract class AbstractActivity extends AppCompatActivity implements IAbstractActivity {

    private final CompositeDisposable resumeDisposable = new CompositeDisposable();
    private final CompositeDisposable destroyDisposable = new CompositeDisposable();

    private final String logToken = "[" + this.getClass().getName() + "]";

    protected Insets currentWindowInsets;

    private static final String ACTION_CLEAR_BACKSTACK = "cgeo.geocaching.ACTION_CLEAR_BACKSTACK";

    protected final void setTheme() {
        ActivityMixin.setTheme(this);
    }

    // edge2edge parametrization, see configureEdge2Edge()
    private static final int DEFAULT_INSETS =
            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime();
    //private int addInsets = 0;
    //private boolean skipActionBarInsetCalculation = false;

    public void setUpNavigationEnabled(final boolean enabled) {
        final ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(enabled);
        }
    }

    @Override
    public final void showToast(final String text) {
        ActivityMixin.showToast(this, text);
    }

    public final void showToast(final int textId) {
        showToast(LocalizationUtils.getString(textId));
    }

    @Override
    public final void showShortToast(final String text) {
        ActivityMixin.showShortToast(this, text);
    }

    public final void showShortToast(final int textId) {
        showShortToast(LocalizationUtils.getString(textId));
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        Log.v(logToken + ".onOptionsItemSelected(" + item.getItemId() + "/" + item.getTitle() + ")");
        if (item.getItemId() == android.R.id.home) {
            return ActivityMixin.navigateUp(this);
        }
        return super.onOptionsItemSelected(item);
    }

    protected void resumeDisposables(final Disposable... resumeDisposable) {
        this.resumeDisposable.addAll(resumeDisposable);
    }

    /**
     * Register disposables which are disposed once this activity is destroyed. Use this for work which has to
     * survive a pause (a running login, a file move, ...) but must not outlive the activity. For everything which
     * is only relevant while the activity is in the foreground use {@link #resumeDisposables(Disposable...)}.
     */
    public void destroyDisposables(final Disposable... destroyDisposable) {
        this.destroyDisposable.addAll(destroyDisposable);
    }

    @Override
    public void onPause() {
        Log.v(logToken + ".onPause");
        resumeDisposable.clear();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        Log.v(logToken + ".onDestroy()");
        destroyDisposable.clear();
        super.onDestroy();
    }

    protected static void disableSuggestions(final EditText edit) {
        EditUtils.disableSuggestions(edit);
    }

    @Override
    public void invalidateOptionsMenuCompatible() {
        Log.v(logToken + ".invalidateOptionsMenuCompatible");
        ActivityMixin.invalidateOptionsMenu(this);
    }

    @Override
    protected void attachBaseContext(final Context newBase) {
        // Apply user-selected locale to activity context
        final Locale locale = Settings.getApplicationLocale();
        // Android sets the default locale back to the system's when an activity starts,
        // restore it for Java-side formatting (e.g. dates), see CgeoApplication.initApplicationLocale()
        Locale.setDefault(locale);
        super.attachBaseContext(newBase);
        // Apply user-selected locale as override configuration instead of wrapping the base context
        // with createConfigurationContext(): the latter detaches the activity's Resources from the
        // activity-tracked resources of ResourcesManager, which can lead to stale AssetManagers and
        // Resources$NotFoundException ("File res/xx.xml from xml type layout resource ID ...", see #18916)
        final Configuration override = new Configuration();
        override.setLocale(Settings.getApplicationLocale());
        // keep the night mode AppCompat applied via its own wrapper context, otherwise it gets lost (see #18991)
        override.uiMode = getBaseContext().getResources().getConfiguration().uiMode;
        applyOverrideConfiguration(override);
    }

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        Log.v(logToken + ".onCreate(Bundle)");


        try {
            super.onCreate(savedInstanceState);
        } catch (Exception e) {
            Log.e(e.toString());
            throw e;
        }

        this.getLifecycle().addObserver(new LifecycleAwareBroadcastReceiver(this, ACTION_CLEAR_BACKSTACK) {
            @Override
            public void onReceive(final Context context, final Intent intent) {
                finish();
            }
        });

        try {
            supportRequestWindowFeature(Window.FEATURE_INDETERMINATE_PROGRESS);
        } catch (final AndroidRuntimeException ex) {
            Log.e("Error requesting indeterminate progress", ex);
        }

        ActivityMixin.onCreate(this, false);
        initEdgeToEdge();
    }

    private void initEdgeToEdge() {
        final Window currentWindow = getWindow();
        //enable edge-to-edge downward-compatible
        WindowCompat.enableEdgeToEdge(currentWindow);
        //set window behaviour
        final WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(currentWindow, currentWindow.getDecorView());

        windowInsetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        //apply edge2edge to activity content view
        ViewCompat.setOnApplyWindowInsetsListener(currentWindow.getDecorView(), (v, windowInsets) -> {
            //calculate and set the activity_content's insets
            this.currentWindowInsets = windowInsets.getInsets(DEFAULT_INSETS);
            //trigger insets recalculation
            refreshActivityContentInsets();
            return windowInsets;
        });

        // TODO: adjust system bars appearance, depending on action bar color and visibility
        ActionBarUtils.setSystemBarAppearance(this);
    }

    /** Call if activityContent's edge-2-edge-padding needs to be reevaluated */
    protected void refreshActivityContentInsets() {
        if (this.currentWindowInsets == null) {
            //method was called before insets were set
            return;
        }
        final View decorView = getWindow() == null ? null : getWindow().getDecorView();
        if (decorView == null) {
            return;
        }
        final View activityContent = decorView.findViewById(R.id.activity_content);
        final View activityWrapper = decorView.findViewById(R.id.activity_content_wrapper);
        final View root = activityWrapper != null ? activityWrapper : activityContent;

        if (root == null) {
            return;
        }

        //let subclasses modify insets according to their needs
        final Insets insets = calculateInsetsForActivityContent(this.currentWindowInsets);
        //apply final insets to activity content
        root.setPadding(
                insets.left < 0 ? this.currentWindowInsets.left : insets.left,
                insets.top < 0 ? this.currentWindowInsets.top : insets.top,
                insets.right < 0 ? this.currentWindowInsets.right : insets.right,
                insets.bottom < 0 ? this.currentWindowInsets.bottom : insets.bottom);

    }

    /** Overwrite to manipulate edge-2-edge-insets for activitycontent in subclasses */
    @NonNull
    protected Insets calculateInsetsForActivityContent(@NonNull final Insets insets) {
        return insets;
    }

    public void clearBackStack() {
        LocalBroadcastManager.getInstance(this).sendBroadcast(new Intent(ACTION_CLEAR_BACKSTACK));
    }

    protected void setThemeAndContentView(@LayoutRes final int resourceLayoutID) {
        setThemeAndContentView(resourceLayoutID, false);
    }

    protected void setThemeAndContentView(final ViewBinding binding) {
        ActivityMixin.setTheme(this, false);
        setContentView(binding.getRoot());
    }

    protected void setThemeAndContentView(@LayoutRes final int resourceLayoutID, final boolean isDialog) {
        Log.v(logToken + ".setThemeAndContentView(resourceLayoutId=" + resourceLayoutID + ", isDialog= " + isDialog + ")");
        ActivityMixin.setTheme(this, isDialog);
        setContentView(resourceLayoutID);
    }

    @Override
    public void setContentView(@LayoutRes final int layoutResID) {
        Log.v(logToken + ".setContentView(" + layoutResID + ")");
        super.setContentView(layoutResID);

        // initialize the action bar title with the activity title for single source
        ActivityMixin.setTitle(this, getTitle());
    }

    protected void hideKeyboard() {
        Keyboard.hide(this);
    }

    protected void extractWaypoints(@Nullable final CharSequence text, @Nullable final Geocache cache) {
        if (cache != null) {
            final int previousNumberOfWaypoints = cache.getWaypoints().size();
            final boolean success = cache.addCacheArtefactsFromText(HtmlUtils.extractText(text), true, LocalizationUtils.getString(R.string.cache_description), true, null);
            final int waypointsAdded = cache.getWaypoints().size() - previousNumberOfWaypoints;
            showToast(LocalizationUtils.getPlural(R.plurals.extract_waypoints_result, waypointsAdded));
            if (success) {
                GeocacheChangedBroadcastReceiver.sendBroadcast(this, cache.getGeocode());
            }
        } else {
            showToast(LocalizationUtils.getPlural(R.plurals.extract_waypoints_result, 0));
        }
    }

    protected void scanForCalculatedWaypoints(@Nullable final Geocache cache) {
        if (cache != null) {
            final List<String> toScan = new ArrayList<>();
            final List<Pair<String, String>> existingCoords = new ArrayList<>();
            toScan.add(TextUtils.stripHtml(cache.getDescription()));
            toScan.add(cache.getHint());
            for (Waypoint w : cache.getWaypoints()) {
                toScan.add(w.getNote());
                if (w.isCalculated()) {
                    final CalculatedCoordinate cc = CalculatedCoordinate.createFromConfig(w.getCalcStateConfig());
                    existingCoords.add(new Pair<>(cc.getLatitudePattern(), cc.getLongitudePattern()));
                }
            }
            final List<Pair<String, String>> patterns = FormulaUtils.scanForCoordinates(toScan, existingCoords);
            if (patterns.isEmpty()) {
                ActivityMixin.showShortToast(this, R.string.variables_scanlisting_nopatternfound);
            } else {
                final SimpleDialog.ItemSelectModel<Pair<String, String>> model = new SimpleDialog.ItemSelectModel<>();
                model.setItems(patterns).setDisplayMapper((s) -> TextParam.text("`" + s.first + " | " + s.second + "`").setMarkdown(true));

                SimpleDialog.of(this).setTitle(TextParam.id(R.string.variables_scanlisting_choosepattern_title))
                        .selectMultiple(model, set -> {
                            final List<Pair<String, String>> sortedSelection = patterns.stream()
                                    .filter(set::contains)
                                    .collect(Collectors.toList());

                            final int added = cache.addCalculatedWaypoints(sortedSelection, LocalizationUtils.getString(R.string.calccoord_generate_waypointnameprefix));
                            if (added > 0) {
                                DataStore.saveCache(cache, EnumSet.of(LoadFlags.SaveFlag.DB));
                                GeocacheChangedBroadcastReceiver.sendBroadcast(this, cache.getGeocode());
                            }
                        });
            }
        } else {
            showToast(LocalizationUtils.getPlural(R.plurals.extract_waypoints_result, 0));
        }
    }

    @Override
    public void finish() {
        Log.v(logToken + ".finish()");
        super.finish();
    }

    @Override
    protected void onStop() {
        Log.v(logToken + ".onStop()");
        super.onStop();
    }

    @Override
    protected void onStart() {
        Log.v(logToken + ".onStart()");
        super.onStart();
    }

    @Override
    protected void onResume() {
        Log.v(logToken + ".onResume()");
        super.onResume();
    }

    @Override
    protected void onRestart() {
        Log.v(logToken + ".onRestart()");
        super.onRestart();
    }
}
