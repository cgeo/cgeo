package cgeo.geocaching;

import cgeo.geocaching.activity.AbstractActivity;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.activity.INavigationSource;
import cgeo.geocaching.activity.Progress;
import cgeo.geocaching.activity.TabbedViewPagerActivity;
import cgeo.geocaching.activity.TabbedViewPagerFragment;
import cgeo.geocaching.apps.cachelist.MapsMeCacheListApp;
import cgeo.geocaching.apps.navi.NavigationAppFactory;
import cgeo.geocaching.calendar.CalendarAdder;
import cgeo.geocaching.command.AbstractCommand;
import cgeo.geocaching.command.MoveToListAndRemoveFromOthersCommand;
import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.connector.al.ALConnector;
import cgeo.geocaching.connector.capability.IFavoriteCapability;
import cgeo.geocaching.connector.capability.IIgnoreCapability;
import cgeo.geocaching.connector.capability.PersonalNoteCapability;
import cgeo.geocaching.connector.capability.PgcChallengeCheckerCapability;
import cgeo.geocaching.connector.capability.WatchListCapability;
import cgeo.geocaching.connector.internal.InternalConnector;
import cgeo.geocaching.connector.trackable.TrackableBrand;
import cgeo.geocaching.connector.trackable.TrackableConnector;
import cgeo.geocaching.contacts.ContactsHelper;
import cgeo.geocaching.contacts.IContactCardProvider;
import cgeo.geocaching.databinding.CachedetailDescriptionPageBinding;
import cgeo.geocaching.databinding.CachedetailDetailsPageBinding;
import cgeo.geocaching.databinding.CachedetailImagegalleryPageBinding;
import cgeo.geocaching.databinding.CachedetailInventoryPageBinding;
import cgeo.geocaching.databinding.CachedetailWaypointsPageBinding;
import cgeo.geocaching.enumerations.CacheType;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.enumerations.LoadFlags.SaveFlag;
import cgeo.geocaching.enumerations.StatusCode;
import cgeo.geocaching.enumerations.WaypointType;
import cgeo.geocaching.export.FieldNoteExport;
import cgeo.geocaching.export.FieldNoteExportTask;
import cgeo.geocaching.export.GpxExport;
import cgeo.geocaching.export.GpxExportTask;
import cgeo.geocaching.export.PersonalNoteExport;
import cgeo.geocaching.list.StoredList;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.GeopointFormatter;
import cgeo.geocaching.location.Units;
import cgeo.geocaching.log.CacheLogsViewCreator;
import cgeo.geocaching.log.LogCacheActivity;
import cgeo.geocaching.log.LoggingUI;
import cgeo.geocaching.models.CacheArtefactParser;
import cgeo.geocaching.models.CalculatedCoordinate;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.Image;
import cgeo.geocaching.models.Trackable;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.network.HtmlImage;
import cgeo.geocaching.network.Network;
import cgeo.geocaching.permission.PermissionAction;
import cgeo.geocaching.permission.PermissionContext;
import cgeo.geocaching.sensors.GeoData;
import cgeo.geocaching.sensors.GeoDirHandler;
import cgeo.geocaching.sensors.LocationDataProvider;
import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.speech.SpeechService;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.storage.extension.OneTimeDialogs;
import cgeo.geocaching.ui.AnchorAwareLinkMovementMethod;
import cgeo.geocaching.ui.CacheDetailsCreator;
import cgeo.geocaching.ui.CompassMiniView;
import cgeo.geocaching.ui.CoordinatesFormatSwitcher;
import cgeo.geocaching.ui.DecryptTextClickListener;
import cgeo.geocaching.ui.FastScrollListener;
import cgeo.geocaching.ui.ImageActivityHelper;
import cgeo.geocaching.ui.ImageGalleryView;
import cgeo.geocaching.ui.SimpleItemListModel;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.ToggleItemType;
import cgeo.geocaching.ui.TrackableListAdapter;
import cgeo.geocaching.ui.UserClickListener;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.CoordinateInputDialog;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.ui.dialog.EditNoteDialog;
import cgeo.geocaching.ui.dialog.EditNoteDialog.EditNoteDialogListener;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.ui.recyclerview.RecyclerViewProvider;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.AngleUtils;
import cgeo.geocaching.utils.CacheInfoBoxes;
import cgeo.geocaching.utils.CalendarUtils;
import cgeo.geocaching.utils.CheckerUtils;
import cgeo.geocaching.utils.ClipboardUtils;
import cgeo.geocaching.utils.CollectionStream;
import cgeo.geocaching.utils.CommonUtils;
import cgeo.geocaching.utils.CryptUtils;
import cgeo.geocaching.utils.DisposableHandler;
import cgeo.geocaching.utils.EmojiUtils;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.ImageLoader;
import cgeo.geocaching.utils.ImageUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.MapMarkerUtils;
import cgeo.geocaching.utils.MarkdownUtils;
import cgeo.geocaching.utils.MenuUtils;
import cgeo.geocaching.utils.OfflineTranslateUtils;
import cgeo.geocaching.utils.ProgressBarDisposableHandler;
import cgeo.geocaching.utils.ProgressButtonDisposableHandler;
import cgeo.geocaching.utils.ShareUtils;
import cgeo.geocaching.utils.SimpleDisposableHandler;
import cgeo.geocaching.utils.TextUtils;
import cgeo.geocaching.utils.TranslationUtils;
import cgeo.geocaching.utils.ViewOrientation;
import cgeo.geocaching.utils.formulas.VariableList;
import cgeo.geocaching.utils.functions.Action1;
import cgeo.geocaching.utils.html.HtmlStyle;
import cgeo.geocaching.utils.html.HtmlUtils;
import cgeo.geocaching.utils.html.UnknownTagsHandler;
import cgeo.geocaching.utils.offlinetranslate.ITranslatorImpl;
import cgeo.geocaching.utils.offlinetranslate.TranslateAccessor;
import cgeo.geocaching.wherigo.WherigoViewUtils;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.util.Linkify;
import android.util.Pair;
import android.view.ContextMenu;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnLongClickListener;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.TextView.BufferType;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.text.HtmlCompat;
import androidx.fragment.app.FragmentManager;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import com.google.android.material.button.MaterialButton;
import io.noties.markwon.Markwon;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.functions.Function;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.IterableUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.text.StringEscapeUtils;

/**
 * Activity to handle all single-cache-stuff.
 * <br>
 * e.g. details, description, logs, waypoints, inventory, variables...
 */
public class CacheDetailActivity extends TabbedViewPagerActivity
        implements IContactCardProvider, CacheMenuHandler.ActivityInterface, INavigationSource, EditNoteDialogListener {

    private static final int MESSAGE_FAILED = -1;
    private static final int MESSAGE_SUCCEEDED = 1;
    private static final int REQUEST_CODE_LOG = 1001;

    private static final String EXTRA_FORCE_WAYPOINTSPAGE = "cgeo.geocaching.extra.cachedetail.forceWaypointsPage";
    private static final String EXTRA_EDIT_PERSONALNOTE = "cgeo.geocaching.extra.cachedetail.editPersonalNote";

    public static final String STATE_PAGE_INDEX = "cgeo.geocaching.pageIndex";
    public static final String STATE_IMAGE_GALLERY = "cgeo.geocaching.imageGallery";
    private static final String STATE_PERSONAL_NOTE_IMAGE_HELPER = "cgeo.geocaching.personalNoteImageHelper";
    public static final String STATE_DESCRIPTION_STYLE = "cgeo.geocaching.descriptionStyle";
    public static final String STATE_SPEECHSERVICE_RUNNING = "cgeo.geocaching.speechServiceRunning";
    public static final String STATE_TRANSLATION_LANGUAGE_SOURCE = "cgeo.geocaching.translation.languageSource";


    // Store Geocode here, as 'cache' is loaded Async.
    private String geocode;
    private Geocache cache;
    private boolean restartSpeechService = false;
    /** whether friends'/own logs are shown on a separate page (fixed for the lifetime of this activity) */
    private boolean friendLogsSeparateTab;
    @NonNull
    private final List<Trackable> genericTrackables = new ArrayList<>();
    private final Progress progress = new Progress();

    private SearchResult search;

    private GeoDirHandler locationUpdater;

    private MenuItem menuItemToggleWaypointsFromNote = null;

    private CompassMiniView compassMiniView;

    /**
     * If another activity is called and can modify the data of this activity, we refresh it on resume.
     */
    private boolean refreshOnResume = false;

    // some views that must be available from everywhere // TODO: Reference can block GC?
    private TextView cacheDistanceView;

    private ImageGalleryView imageGallery;
    /** gallery view for which images are currently being loaded in background (null if none) */
    private ImageGalleryView imageGalleryLoading;
    private int imageGalleryPos = -1;

    private int imageGalleryResultRequestCode = -1;
    private int imageGalleryResultResultCode = -1;
    private Intent imageGalleryData;
    private Bundle imageGalleryState = null;
    private ImageActivityHelper personalNoteImageHelper = null;
    /** images picked for the personal note before the cache was loaded (e.g. after the activity was recreated) */
    private List<Uri> pendingPersonalNoteImageUris = null;
    /** images being attached to the personal note (shown with a progress indicator) or whose upload failed (shown with an X) */
    private final List<NoteImageUpload> personalNoteImageUploads = new ArrayList<>();
    /** service image ids of personal note images being deleted */
    private final Set<String> personalNoteImagesDeleting = new HashSet<>();

    /** an image being attached to the personal note on the website */
    private static final class NoteImageUpload {
        @NonNull final String geocode;
        @NonNull final Uri uri;
        boolean failed = false;

        NoteImageUpload(@NonNull final String geocode, @NonNull final Uri uri) {
            this.geocode = geocode;
            this.uri = uri;
        }
    }

    private final CompositeDisposable createDisposables = new CompositeDisposable();
    /**
     * waypoint selected in context menu. This variable will be gone when the waypoint context menu is a fragment.
     */
    private Waypoint selectedWaypoint;
    /** temporary offline translations of waypoint descriptions, keyed by waypoint id */
    private final Map<Integer, WaypointNoteTranslation> waypointNoteTranslations = new HashMap<>();

    private boolean requireGeodata;
    private final CompositeDisposable geoDataDisposable = new CompositeDisposable();
    private boolean lastActionWasEditNote = false;

    private final EnumSet<TrackableBrand> processedBrands = EnumSet.noneOf(TrackableBrand.class);

    private final PermissionAction<String> openContactCardAction = PermissionAction.register(this, PermissionContext.SEARCH_USER_IN_CONTACTS, user -> new ContactsHelper(this).openContactCard(user));
    private boolean activityIsStartedForEditNote = false;

    private HtmlStyle descriptionStyle = HtmlStyle.DEFAULT;

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        friendLogsSeparateTab = Settings.isFriendLogsSeparateTab();
        super.onCreate(savedInstanceState);
        setThemeAndContentView(R.layout.tabbed_viewpager_activity_refreshable);

        GpxExportTask.attach(this);
        FieldNoteExportTask.attach(this);

        // get parameters
        final Bundle extras = getIntent().getExtras();
        final Uri uri = getIntent().getData();

        // try to get data from extras
        String name = null;
        String guid = null;
        boolean forceWaypointsPage = false;
        boolean forceEditPersonalNote = false;

        if (extras != null) {
            geocode = extras.getString(Intents.EXTRA_GEOCODE);
            name = extras.getString(Intents.EXTRA_NAME);
            guid = extras.getString(Intents.EXTRA_GUID);
            forceWaypointsPage = extras.getBoolean(EXTRA_FORCE_WAYPOINTSPAGE);
            forceEditPersonalNote = extras.getBoolean(EXTRA_EDIT_PERSONALNOTE);
        }

        // When clicking a cache in MapsWithMe, we get back a PendingIntent
        if (StringUtils.isEmpty(geocode)) {
            geocode = MapsMeCacheListApp.getCacheFromMapsWithMe(this, getIntent());
        }

        if (geocode == null && uri != null) {
            geocode = ConnectorFactory.getGeocodeFromURL(uri.toString());
        }

        // try to get data from URI
        if (geocode == null && guid == null && uri != null) {
            final String uriHost = uri.getHost().toLowerCase(Locale.US);
            final String uriPath = uri.getPath().toLowerCase(Locale.US);
            final String uriQuery = uri.getQuery();

            if (uriQuery != null) {
                Log.i("Opening URI: " + uriHost + uriPath + "?" + uriQuery);
            } else {
                Log.i("Opening URI: " + uriHost + uriPath);
            }

            if (uriHost.contains("geocaching.com")) {
                if (Strings.CS.startsWith(uriPath, "/geocache/gc")) {
                    geocode = StringUtils.substringBefore(uriPath.substring(10), "_").toUpperCase(Locale.US);
                } else {
                    geocode = uri.getQueryParameter("wp");
                    guid = uri.getQueryParameter("guid");

                    if (StringUtils.isNotBlank(geocode)) {
                        geocode = geocode.toUpperCase(Locale.US);
                        guid = null;
                    } else if (StringUtils.isNotBlank(guid)) {
                        geocode = null;
                        guid = guid.toLowerCase(Locale.US);
                    } else {
                        showToast(LocalizationUtils.getString(R.string.err_detail_open));
                        finish();
                        return;
                    }
                }
            }
        }

        // no given data
        if (geocode == null && guid == null) {
            showToast(LocalizationUtils.getString(R.string.err_detail_cache));
            finish();
            return;
        }

        // If we open this cache from a search, let's properly initialize the title bar, even if we don't have cache details
        setCacheTitleBar(geocode, name);

        final LoadCacheHandler loadCacheHandler = new LoadCacheHandler(this, progress);

        if (forceEditPersonalNote) {
            progress.setOnDismissListener((dialog) -> {
                activityIsStartedForEditNote = true;
                editPersonalNote(cache, this);
            });
        }

        try {
            String title = LocalizationUtils.getString(R.string.cache);
            if (StringUtils.isNotBlank(name)) {
                title = name;
            } else if (StringUtils.isNotBlank(geocode)) {
                title = geocode;
            }
            progress.show(this, title, LocalizationUtils.getString(R.string.cache_dialog_loading_details), true, loadCacheHandler.disposeMessage());
        } catch (final RuntimeException ignored) {
            // nothing, we lost the window
        }

        locationUpdater = new CacheDetailsGeoDirHandler(this);

        final long requestedPage = forceWaypointsPage ? Page.WAYPOINTS.id :
                savedInstanceState != null ?
                        savedInstanceState.getLong(STATE_PAGE_INDEX, Page.DETAILS.id) :
                        Settings.isOpenLastDetailsPage() ? Settings.getLastDetailsPage() : Page.DETAILS.id;
        // friends' logs are integrated into the logbook page unless a separate page is configured
        final long pageToOpen = requestedPage == Page.LOGSFRIENDS.id && !friendLogsSeparateTab ? Page.LOGS.id : requestedPage;
        if (savedInstanceState != null) {
            if (savedInstanceState.containsKey(STATE_DESCRIPTION_STYLE)) {
                this.descriptionStyle = CommonUtils.intToEnum(HtmlStyle.class, savedInstanceState.getInt(STATE_DESCRIPTION_STYLE), this.descriptionStyle);
            }
            restartSpeechService = (savedInstanceState.getInt(STATE_SPEECHSERVICE_RUNNING, 0) > 0);

            if (savedInstanceState.containsKey(STATE_TRANSLATION_LANGUAGE_SOURCE)) {
                final OfflineTranslateUtils.Language newLanguage = new OfflineTranslateUtils.Language(savedInstanceState.getString(STATE_TRANSLATION_LANGUAGE_SOURCE));
                if (newLanguage.isValid()) {
                    translationStatus.setSourceLanguage(newLanguage);
                    translationStatus.setNeedsRetranslation();
                }
            }
        }

        imageGalleryState = savedInstanceState == null ? null : savedInstanceState.getBundle(STATE_IMAGE_GALLERY);

        personalNoteImageHelper = new ImageActivityHelper(this, (requestCode, imageUris, userKey) -> addPersonalNoteImages(imageUris));
        final Bundle personalNoteImageHelperState = savedInstanceState == null ? null : savedInstanceState.getBundle(STATE_PERSONAL_NOTE_IMAGE_HELPER);
        if (personalNoteImageHelperState != null) {
            personalNoteImageHelper.setState(personalNoteImageHelperState);
        }

        createViewPager(pageToOpen, getOrderedPages(), currentPageId -> {
            if (Settings.isOpenLastDetailsPage()) {
                Settings.setLastDetailsPage((int) (long) currentPageId);
            }
            requireGeodata = currentPageId == Page.DETAILS.id;
            // resume location access
            startOrStopGeoDataListener(false);
        }, true);
        requireGeodata = pageToOpen == Page.DETAILS.id;

        final String realGeocode = geocode;
        final String realGuid = guid;
        AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
            search = Geocache.searchByGeocode(realGeocode, StringUtils.isBlank(realGeocode) ? realGuid : null, false, loadCacheHandler);
            loadCacheHandler.sendMessage(Message.obtain());
        });

        // Load Generic Trackables
        if (StringUtils.isNotBlank(geocode)) {
            createDisposables.add(AndroidRxUtils.bindActivity(this,
                    // Obtain the active connectors and load trackables in parallel.
                    Observable.fromIterable(ConnectorFactory.getGenericTrackablesConnectors()).flatMap((Function<TrackableConnector, Observable<Trackable>>) trackableConnector -> {
                        processedBrands.add(trackableConnector.getBrand());
                        return Observable.defer(() -> Observable.fromIterable(trackableConnector.searchTrackables(geocode))).subscribeOn(AndroidRxUtils.networkScheduler);
                    }).toList()).subscribe(trackables -> {
                // Todo: this is not really a good method, it may lead to duplicates ; ie: in OC connectors.
                // Store trackables.
                genericTrackables.addAll(trackables);
                if (!trackables.isEmpty()) {
                    // Update the UI if any trackables were found.
                    notifyDataSetChanged();
                }
            }));
        }

        // get notified on async cache changes (e.g.: waypoint creation from map or background refresh)
        getLifecycle().addObserver(new GeocacheChangedBroadcastReceiver(this, true) {
            @Override
            protected void onReceive(final Context context, final String geocode) {
                if (GeocacheChangedBroadcastReceiver.NAMED_FILTER_CHANGED.equals(geocode)) {
                    notifyDataSetChanged();
                    return;
                }
                if (cache != null && cache.getGeocode().equals(geocode)) {
                    notifyDataSetChanged();
                }
            }
        });

        // "go to" functionality deprecation notice
        if (Strings.CS.equals(geocode, InternalConnector.GEOCODE_HISTORY_CACHE)) {
            Dialogs.basicOneTimeMessage(this, OneTimeDialogs.DialogType.GOTO_DEPRECATION_NOTICE);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull final Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_PAGE_INDEX, getCurrentPageId());
        outState.putBundle(STATE_IMAGE_GALLERY, imageGallery == null ? imageGalleryState : imageGallery.getState());
        if (personalNoteImageHelper != null) {
            outState.putBundle(STATE_PERSONAL_NOTE_IMAGE_HELPER, personalNoteImageHelper.getState());
        }
        outState.putInt(STATE_DESCRIPTION_STYLE, CommonUtils.enumToInt(this.descriptionStyle));
        outState.putInt(STATE_SPEECHSERVICE_RUNNING, SpeechService.isRunning() ? 1 : 0);

        outState.putString(STATE_TRANSLATION_LANGUAGE_SOURCE, this.translationStatus.isTranslated() ? this.translationStatus.getSourceLanguage().getCode() : "");
    }

    private void startOrStopGeoDataListener(final boolean initial) {
        final boolean start;
        if (Settings.useLowPowerMode()) {
            geoDataDisposable.clear();
            start = requireGeodata;
        } else {
            start = initial;
        }
        if (start) {
            geoDataDisposable.add(locationUpdater.start(GeoDirHandler.UPDATE_GEODIR));
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        // resume location access
        startOrStopGeoDataListener(true);

        if (refreshOnResume) {
            notifyDataSetChanged();
            refreshOnResume = false;
        }
    }

    @Override
    public void onPause() {
        geoDataDisposable.clear();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        createDisposables.clear();
        if (cache != null) {
            cache.setChangeNotificationHandler(null);
        }
        super.onDestroy();
    }

    @Override
    public void onCreateContextMenu(final ContextMenu menu, final View view, final ContextMenu.ContextMenuInfo info) {
        super.onCreateContextMenu(menu, view, info);
        final int viewId = view.getId();
        if (viewId == R.id.waypoint && selectedWaypoint != null) {
            menu.setHeaderTitle(selectedWaypoint.getName() + " (" + LocalizationUtils.getString(R.string.waypoint) + ")");
            getMenuInflater().inflate(R.menu.waypoint_options, menu);
            final boolean isOriginalWaypoint = selectedWaypoint.getWaypointType() == WaypointType.ORIGINAL;
            menu.findItem(R.id.menu_waypoint_reset_cache_coords).setVisible(isOriginalWaypoint);
            menu.findItem(R.id.menu_waypoint_edit).setVisible(!isOriginalWaypoint);
            menu.findItem(R.id.menu_waypoint_geofence).setVisible(selectedWaypoint.canChangeGeofence());
            menu.findItem(R.id.menu_waypoint_visited).setVisible(!selectedWaypoint.isVisited());
            menu.findItem(R.id.menu_waypoint_duplicate).setVisible(!isOriginalWaypoint);
            menu.findItem(R.id.menu_waypoint_delete).setVisible(!isOriginalWaypoint || selectedWaypoint.belongsToUserDefinedCache());
            final boolean hasCoords = selectedWaypoint.getCoords() != null;
            final MenuItem defaultNavigationMenu = menu.findItem(R.id.menu_waypoint_navigate_default);
            defaultNavigationMenu.setVisible(hasCoords);
            defaultNavigationMenu.setTitle(NavigationAppFactory.getDefaultNavigationApplication().getName());
            menu.findItem(R.id.menu_waypoint_navigate).setVisible(hasCoords);
            menu.findItem(R.id.menu_waypoint_caches_around).setVisible(hasCoords);
            menu.findItem(R.id.menu_waypoint_copy_coordinates).setVisible(hasCoords);
            final boolean canClearCoords = hasCoords && (selectedWaypoint.isUserDefined() || selectedWaypoint.isOriginalCoordsEmpty());
            menu.findItem(R.id.menu_waypoint_clear_coordinates).setVisible(canClearCoords);
            menu.findItem(R.id.menu_waypoint_toclipboard).setVisible(true);
            menu.findItem(R.id.menu_waypoint_open_geochecker).setVisible(CheckerUtils.getCheckerUrl(cache) != null);
            menu.findItem(R.id.menu_waypoint_translate).setVisible(TranslationUtils.isEnabled());
            menu.findItem(R.id.menu_waypoint_translate).setTitle(TranslationUtils.getTranslationLabel());
            menu.findItem(R.id.menu_waypoint_translate_offline).setVisible(StringUtils.isNotBlank(selectedWaypoint.getNote())
                    && OfflineTranslateUtils.isTargetLanguageValid() && !TranslateAccessor.get().getSupportedLanguages().isEmpty());
        }
    }

    @Override
    public boolean onContextItemSelected(final MenuItem item) {
        final int itemId = item.getItemId();
        if (itemId == R.id.menu_waypoint_edit) {
            // waypoints
            if (selectedWaypoint != null) {
                ensureSaved();
                EditWaypointActivity.startActivityEditWaypoint(this, cache, selectedWaypoint.getId());
                setNeedsRefresh();
            }
        } else if (itemId == R.id.menu_waypoint_geofence) {
            if (selectedWaypoint != null) {
                ensureSaved();
                SimpleDialog.of(this)
                        .setTitle(TextParam.id(R.string.waypoint_geofence))
                        .setMessage(TextParam.id(R.string.waypoint_geofence_summary))
                        .input(
                                new SimpleDialog.InputOptions().setInitialValue(String.valueOf(selectedWaypoint.getGeofence())).setInputType(InputType.TYPE_CLASS_NUMBER),
                                result -> {
                                    float newValue = 0;
                                    try {
                                        newValue = Float.parseFloat(result);
                                    } catch (NumberFormatException ignore) {
                                        // ignore
                                    }
                                    selectedWaypoint.setGeofence(newValue);
                                    saveAndNotify();
                                }
                );
                refreshOnResume = true;
            }
        } else if (itemId == R.id.menu_waypoint_visited) {
            if (selectedWaypoint != null) {
                ensureSaved();
                AndroidRxUtils.andThenOnUi(AndroidRxUtils.computationScheduler, () -> {
                    selectedWaypoint.setVisited(true);
                    saveAndNotify();
                }, this::notifyDataSetChanged);
            }
        } else if (itemId == R.id.menu_waypoint_copy_coordinates) {
            if (selectedWaypoint != null) {
                final Geopoint coordinates = selectedWaypoint.getCoords();
                if (coordinates != null) {
                    ClipboardUtils.copyToClipboard(
                            GeopointFormatter.reformatForClipboard(coordinates.toString()));
                    showToast(LocalizationUtils.getString(R.string.clipboard_copy_ok));
                }
            }
        } else if (itemId == R.id.menu_waypoint_clear_coordinates) {
            if (selectedWaypoint != null) {
                ensureSaved();
                new ClearCoordinatesCommand(this, cache, selectedWaypoint).execute();
            }
        } else if (itemId == R.id.menu_waypoint_duplicate) {
            ensureSaved();
            AndroidRxUtils.andThenOnUi(AndroidRxUtils.computationScheduler, () -> {
                if (cache.duplicateWaypoint(selectedWaypoint, true) != null) {
                    saveAndNotify();
                    return true;
                }
                return false;
            }, result -> {
                if (result) {
                    notifyDataSetChanged();
                }
            });
        } else if (itemId == R.id.menu_waypoint_toclipboard) {
            if (selectedWaypoint != null) {
                ensureSaved();
                ClipboardUtils.copyToClipboard(selectedWaypoint.reformatForClipboard());
                showToast(LocalizationUtils.getString(R.string.clipboard_copy_ok));
            }
        } else if (itemId == R.id.menu_waypoint_open_geochecker) {
            if (selectedWaypoint != null) {
                ensureSaved();
                final Pair<String, CheckerUtils.GeoChecker> geocheckerData = CheckerUtils.getCheckerData(cache, selectedWaypoint.getCoords());
                if (geocheckerData != null) {
                    if (!geocheckerData.second.allowsCoordinate()) {
                        final Geopoint coordinates = selectedWaypoint.getCoords();
                        if (coordinates != null) {
                            ClipboardUtils.copyToClipboard(GeopointFormatter.reformatForClipboard(coordinates.toString()));
                        }
                    }
                    ShareUtils.openUrl(this, geocheckerData.first, true);
                }
            }
        } else if (itemId == R.id.menu_waypoint_delete) {
            ensureSaved();
            final int waypointPos = WaypointsViewCreator.indexOfWaypoint(cache, selectedWaypoint);
            AndroidRxUtils.andThenOnUi(AndroidRxUtils.computationScheduler, () -> {
                if (cache.deleteWaypoint(selectedWaypoint)) {
                    saveAndNotify();
                    return true;
                }
                return false;
            }, result -> {
                if (result) {
                    if (waypointPos > 0) {
                        // set new list position to avoid jumping to the top
                        selectedWaypoint = WaypointsViewCreator.createWaypointList(cache, false).get(waypointPos - 1);
                    }
                    notifyDataSetChanged();
                    GeocacheChangedBroadcastReceiver.sendBroadcast(CacheDetailActivity.this, cache.getGeocode());
                }
            });
        } else if (itemId == R.id.menu_waypoint_navigate_default) {
            if (selectedWaypoint != null) {
                NavigationAppFactory.startDefaultNavigationApplication(1, this, selectedWaypoint);
            }
        } else if (itemId == R.id.menu_waypoint_navigate) {
            if (selectedWaypoint != null) {
                NavigationAppFactory.showNavigationMenu(this, null, selectedWaypoint, null);
            }
        } else if (itemId == R.id.menu_waypoint_caches_around) {
            if (selectedWaypoint != null) {
                final Geopoint coordinates = selectedWaypoint.getCoords();
                if (coordinates != null) {
                    CacheListActivity.startActivityCoordinates(this, coordinates, selectedWaypoint.getName());
                }
            }
        } else if (itemId == R.id.menu_waypoint_reset_cache_coords) {
            ensureSaved();
            if (ConnectorFactory.getConnector(cache).supportsOwnCoordinates()) {
                createResetCacheCoordinatesDialog(selectedWaypoint).show();
            } else {
                final HandlerResetCoordinates handler = new HandlerResetCoordinates(this, false);
                handler.showProgress();
                resetCoords(cache, handler, selectedWaypoint, true, false);
            }
        } else if (itemId == R.id.menu_waypoint_translate) {
            if (selectedWaypoint != null) {
                TranslationUtils.translate(this, TranslationUtils.prepareForTranslation(selectedWaypoint.getName(), selectedWaypoint.getNote()));
            }
        } else if (itemId == R.id.menu_waypoint_translate_offline) {
            if (selectedWaypoint != null) {
                toggleWaypointNoteTranslation(selectedWaypoint);
            }
        } else if (itemId == R.id.menu_calendar) {
            CalendarAdder.addToCalendar(this, cache);
        }
        return true;
    }

    private void toggleWaypointNoteTranslation(final Waypoint waypoint) {
        final int waypointId = waypoint.getId();
        final WaypointNoteTranslation existing = waypointNoteTranslations.remove(waypointId);
        if (existing != null && Strings.CS.equals(existing.originalNote, waypoint.getNote())) {
            reinitializePage(Page.WAYPOINTS.id);
            return;
        }
        final String note = waypoint.getNote();
        // plain-text notes are converted to HTML so that line breaks survive the HTML-based translation
        final String noteHtml = TextUtils.containsHtml(note) ? note : StringEscapeUtils.escapeHtml4(note).replace("\n", "<br>");
        final OfflineTranslateUtils.Status status = new OfflineTranslateUtils.Status();
        status.startTranslation(1, null, null);
        OfflineTranslateUtils.translateTextAutoDetectLng(this, status, HtmlUtils.extractText(noteHtml),
                unsupportedLng -> showToast(LocalizationUtils.getString(R.string.translator_language_unsupported, unsupportedLng)),
                downloadingModel -> showShortToast(R.string.translator_model_download_notification),
                translator -> {
                    if (null == translator) {
                        runOnUiThread(() -> showToast(LocalizationUtils.getString(R.string.translator_translation_initerror)));
                        return;
                    }
                    OfflineTranslateUtils.translateParagraph(translator, status, noteHtml, translated -> runOnUiThread(() -> {
                        waypointNoteTranslations.put(waypointId, new WaypointNoteTranslation(note, translated.toString(), new OfflineTranslateUtils.Language(translator.getSourceLanguage())));
                        selectedWaypoint = waypoint;
                        reinitializePage(Page.WAYPOINTS.id);
                    }), e -> runOnUiThread(() -> showToast(LocalizationUtils.getString(R.string.translator_translation_error, e.getMessage()))));
                });
    }

    private static final class WaypointNoteTranslation {
        /** note the translation was made for, a changed note invalidates the translation */
        private final String originalNote;
        private final String translatedHtml;
        private final OfflineTranslateUtils.Language sourceLanguage;

        WaypointNoteTranslation(final String originalNote, final String translatedHtml, final OfflineTranslateUtils.Language sourceLanguage) {
            this.originalNote = originalNote;
            this.translatedHtml = translatedHtml;
            this.sourceLanguage = sourceLanguage;
        }
    }

    @Override
    public void showContactCard(final String userName) {
        openContactCardAction.launch(userName);
    }

    private abstract static class AbstractWaypointModificationCommand extends AbstractCommand {
        protected final Waypoint waypoint;
        protected final Geocache cache;

        protected AbstractWaypointModificationCommand(final CacheDetailActivity context, final Geocache cache, final Waypoint waypoint) {
            super(context);
            this.cache = cache;
            this.waypoint = waypoint;
        }

        @Override
        protected void onFinished() {
            ((CacheDetailActivity) getContext()).notifyDataSetChanged();
        }

        @Override
        protected void onFinishedUndo() {
            ((CacheDetailActivity) getContext()).notifyDataSetChanged();
        }
    }

    private static final class ClearCoordinatesCommand extends AbstractWaypointModificationCommand {

        private Geopoint coords;

        ClearCoordinatesCommand(final CacheDetailActivity context, final Geocache cache, final Waypoint waypoint) {
            super(context, cache, waypoint);
        }

        @Override
        protected void doCommand() {
            coords = waypoint.getCoords();
            waypoint.setCoords(null);
            CacheDetailActivity.saveAndNotify(getContext(), cache);
        }

        @Override
        protected void undoCommand() {
            waypoint.setCoords(coords);
            CacheDetailActivity.saveAndNotify(getContext(), cache);
        }

        @Override
        protected String getResultMessage() {
            return LocalizationUtils.getString(R.string.info_waypoint_coordinates_cleared);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        CacheMenuHandler.addMenuItems(this, menu, cache);
        CacheMenuHandler.initDefaultNavigationMenuItem(menu, this);
        return true;
    }

    private void setMenuPreventWaypointsFromNote(final boolean preventWaypointsFromNote) {
        ToggleItemType.WAYPOINTS_FROM_NOTE.toggleMenuItem(menuItemToggleWaypointsFromNote, preventWaypointsFromNote);
    }

    @Override
    public boolean onPrepareOptionsMenu(final Menu menu) {
        final IConnector connector = null != cache ? ConnectorFactory.getConnector(cache) : null;
        final boolean isUDC = null != connector && connector.equals(InternalConnector.getInstance());

        CacheMenuHandler.onPrepareOptionsMenu(menu, cache, false);
        LoggingUI.onPrepareOptionsMenu(menu, cache);
        MenuUtils.setVisible(menu.findItem(R.id.menu_set_coordinates), isUDC);
        MenuUtils.setVisible(menu.findItem(R.id.menu_translate), cache != null && TranslationUtils.isEnabled());
        menu.findItem(R.id.menu_translate).setTitle(TranslationUtils.getTranslationLabel());

        if (cache != null) {
            // top level menu items
            if (getUseLiveCompassInNavigationAction() && cache.getCoords() != null) {
                initCompassMiniView();
            }

            final MenuItem ttsMenuItem = menu.findItem(R.id.menu_tts_toggle);
            ttsMenuItem.setVisible(!cache.isGotoHistoryUDC());
            ToggleItemType.TOGGLE_SPEECH.toggleMenuItem(ttsMenuItem, SpeechService.isRunning());

            if (connector instanceof PgcChallengeCheckerCapability) {
                menu.findItem(R.id.menu_challenge_checker).setVisible(((PgcChallengeCheckerCapability) connector).isChallengeCache(cache));
            }
            menu.findItem(R.id.menu_edit_personalnote).setVisible(true);

            // submenu waypoints
            menu.findItem(R.id.menu_delete_userdefined_waypoints).setVisible(cache.isOffline() && cache.hasUserdefinedWaypoints());
            menu.findItem(R.id.menu_delete_generated_waypoints).setVisible(cache.isOffline() && cache.hasGeneratedWaypoints());
            menu.findItem(R.id.menu_set_waypoints_to_visited).setVisible(cache.isOffline() && cache.hasWaypoints());
            menu.findItem(R.id.menu_extract_waypoints).setVisible(!isUDC);
            menu.findItem(R.id.menu_scan_calculated_waypoints).setVisible(!isUDC);
            menu.findItem(R.id.menu_clear_goto_history).setVisible(cache.isGotoHistoryUDC());
            menu.findItem(R.id.menu_personal_note_store_artefacts).setVisible(cache.isOffline());
            menuItemToggleWaypointsFromNote = menu.findItem(R.id.menu_toggleWaypointsFromNote);
            setMenuPreventWaypointsFromNote(cache.isPreventWaypointsFromNote());
            menuItemToggleWaypointsFromNote.setVisible(!cache.isGotoHistoryUDC());
            menu.findItem(R.id.menu_waypoints).setVisible(true);

            // submenu share / export
            menu.findItem(R.id.menu_export).setVisible(true);

            // submenu advanced
            menu.findItem(R.id.menu_ignore).setVisible(connector instanceof IIgnoreCapability && ((IIgnoreCapability) connector).canIgnoreCache(cache));
            menu.findItem(R.id.menu_set_cache_icon).setVisible(true);
            menu.findItem(R.id.menu_advanced).setVisible(cache.getCoords() != null);
            menu.findItem(R.id.menu_change_description_style).setVisible(!DescriptionViewCreator.useMarkdown(cache));
        }

        MenuUtils.enableIconsInOverflowMenu(menu);
        MenuUtils.tintToolbarAndOverflowIconsAndTitles(menu);

        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        if (CacheMenuHandler.onMenuItemSelected(item, this, cache, this::notifyDataSetChanged, false)) {
            return true;
        }

        final int menuItem = item.getItemId();
        if (menuItem == R.id.menu_delete_userdefined_waypoints) {
            dropUserdefinedWaypoints();
        } else if (menuItem == R.id.menu_delete_generated_waypoints) {
            dropGeneratedWaypoints();
        } else if (menuItem == R.id.menu_set_waypoints_to_visited) {
            setWaypointsOfWaypointTypesToVisited();
        } else if (menuItem == R.id.menu_refresh) {
            refreshCache();
        } else if (menuItem == R.id.menu_challenge_checker) {
            ShareUtils.openUrl(this, "https://project-gc.com/Challenges/" + cache.getGeocode());
        } else if (menuItem == R.id.menu_ignore) {
            ignoreCache();
        } else if (menuItem == R.id.menu_set_coordinates) {
            setCoordinates(this);
        } else if (menuItem == R.id.menu_translate) {
            TranslationUtils.translate(this, getListingForTranslate(cache));
        } else if (menuItem == R.id.menu_extract_waypoints) {
            final String searchText = cache.getShortDescription() + ' ' + cache.getDescription();
            extractWaypoints(searchText, cache);
        } else if (menuItem == R.id.menu_scan_calculated_waypoints) {
            scanForCalculatedWaypoints(cache);
        } else if (menuItem == R.id.menu_personal_note_store_artefacts) {
            storeWaypointsInPersonalNote(cache);
        } else if (menuItem == R.id.menu_toggleWaypointsFromNote) {
            cache.setPreventWaypointsFromNote(!cache.isPreventWaypointsFromNote());
            setMenuPreventWaypointsFromNote(cache.isPreventWaypointsFromNote());
            AndroidRxUtils.andThenOnUi(AndroidRxUtils.computationScheduler, this::saveAndNotify, this::notifyDataSetChanged);
        } else if (menuItem == R.id.menu_clear_goto_history) {
            SimpleDialog.of(this).setTitle(R.string.clear_goto_history_title).setMessage(R.string.clear_goto_history).confirm(() -> AndroidRxUtils.andThenOnUi(Schedulers.io(), DataStore::clearGotoHistory, () -> {
                cache = DataStore.loadCache(InternalConnector.GEOCODE_HISTORY_CACHE, LoadFlags.LOAD_ALL_DB_ONLY);
                notifyDataSetChanged();
            }));
        } else if (menuItem == R.id.menu_add_to_route) {
            AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> DataStore.appendToIndividualRoute(cache.getWaypoints()), () -> ActivityMixin.showShortToast(this, R.string.waypoints_appended_to_route));
        } else if (menuItem == R.id.menu_export_gpx) {
            new GpxExport().export(Collections.singletonList(cache), this, cache.getName());
        } else if (menuItem == R.id.menu_export_fieldnotes) {
            new FieldNoteExport().export(Collections.singletonList(cache), this);
        } else if (menuItem == R.id.menu_export_persnotes) {
            new PersonalNoteExport().export(Collections.singletonList(cache), this);
        } else if (menuItem == R.id.menu_edit_personalnote) {
            editPersonalNote(cache, this);
        } else if (menuItem == R.id.menu_navigate) {
            NavigationAppFactory.onMenuItemSelected(item, this, cache);
        } else if (menuItem == R.id.menu_tts_toggle) {
            SpeechService.toggleService(this, cache.getCoords());
            ToggleItemType.TOGGLE_SPEECH.toggleMenuItem(item, SpeechService.isRunning());
        } else if (menuItem == R.id.menu_set_cache_icon) {
            EmojiUtils.selectEmojiPopup(this, cache.getAssignedEmoji(), false, cache, this::setCacheIcon);
        } else if (menuItem == R.id.menu_change_description_style) {
            changeDescriptionStyle();
        } else if (LoggingUI.onMenuItemSelected(item, this, cache, null)) {
            setNeedsRefresh();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }

    private void initCompassMiniView() {
        final CompassMiniView compass = findViewById(R.id.compass_action);
        if (compass != null) {
            this.compassMiniView = compass;
            compassMiniView.setTargetCoords(cache.getCoords());
            compassMiniView.updateCurrentCoords(LocationDataProvider.getInstance().currentGeo().getCoords());
        }
    }

    private boolean getUseLiveCompassInNavigationAction() {
        return Settings.useLiveCompassInNavigationAction();
    }

    private static void openGeochecker(final Activity activity, final Geocache cache) {
        ShareUtils.openUrl(activity, CheckerUtils.getCheckerUrl(cache), true);
    }

    private void setCacheIcon(final String newCacheIcon) {
        ensureSaved();
        cache.setAssignedEmoji(newCacheIcon);
        saveAndNotify(LoadFlags.SAVE_ALL);
        ViewUtils.showShortToast(this, R.string.cache_icon_updated);
        notifyDataSetChanged();
    }

    private void ignoreCache() {
        SimpleDialog.of(this).setTitle(R.string.ignore_confirm_title).setMessage(R.string.ignore_confirm_message).confirm(() -> {
            AndroidRxUtils.andThenOnUi(AndroidRxUtils.networkScheduler,
                    () -> ((IIgnoreCapability) ConnectorFactory.getConnector(cache)).addToIgnorelist(cache),
                    ok -> {
                        if (Boolean.TRUE.equals(ok)) {
                            // For consistency, remove also the local cache immediately from memory cache and database
                            dropCache();
                            DataStore.removeCache(geocode, LoadFlags.REMOVE_ALL);
                            GeocacheChangedBroadcastReceiver.sendBroadcast(geocode);
                            ViewUtils.showToast(this, R.string.ignore_confirm_toast, geocode);
                        }
                    });
        });
    }

    private void setCoordinates(final Activity activity) {
        ensureSaved();
        CoordinateInputDialog.showLocation(activity, this::onCoordinatesUpdated, cache.getCoords());
    }

    public void onCoordinatesUpdated(final Geopoint input) {
        cache.setCoords(input);
        if (cache.isOffline()) {
            storeCache(cache.getLists());
        } else {
            storeCache(false);
        }
    }

    private static final class CacheDetailsGeoDirHandler extends GeoDirHandler {
        private final WeakReference<CacheDetailActivity> activityRef;

        CacheDetailsGeoDirHandler(final CacheDetailActivity activity) {
            this.activityRef = new WeakReference<>(activity);
        }

        @Override
        public void updateGeoDir(@NonNull final GeoData newGeo, final float newDirection) {
            final CacheDetailActivity activity = activityRef.get();
            if (activity == null) {
                return;
            }
            if (activity.cacheDistanceView == null) {
                return;
            }
            if (activity.cache != null && activity.cache.getCoords() != null) {
                activity.cacheDistanceView.setText(Units.getDistanceFromKilometers(newGeo.getCoords().distanceTo(activity.cache.getCoords())));
                activity.cacheDistanceView.bringToFront();
            }
            if (activity.getUseLiveCompassInNavigationAction()) {
                if (activity.compassMiniView != null && activity.compassMiniView == activity.findViewById(R.id.compass_action)) {
                    activity.setActualCoordinates(newGeo.getCoords());
                    activity.setActualHeading(AngleUtils.getDirectionNow(newDirection));
                } else if (activity.cache != null && activity.cache.getCoords() != null) {
                    activity.initCompassMiniView();
                }
            }
        }
    }

    public void setActualCoordinates(@NonNull final Geopoint coords) {
        compassMiniView.updateCurrentCoords(coords);
    }

    public void setActualHeading(final float direction) {
        compassMiniView.updateAzimuth(direction);
    }

    private static final class LoadCacheHandler extends SimpleDisposableHandler {

        LoadCacheHandler(final CacheDetailActivity activity, final Progress progress) {
            super(activity, progress);
        }

        @Override
        public void handleRegularMessage(final Message msg) {
            if (msg.what == UPDATE_LOAD_PROGRESS_DETAIL && msg.obj instanceof String) {
                updateStatusMsg((String) msg.obj);
            } else {
                final CacheDetailActivity activity = (CacheDetailActivity) activityRef.get();
                if (activity == null) {
                    return;
                }
                if (activity.search == null) {
                    showToast(R.string.err_dwld_details_failed);
                    dismissProgress();
                    finishActivity();
                    return;
                }

                if (activity.search.getError() != StatusCode.NO_ERROR) {
                    // Cache not found is not a download error
                    final StatusCode error = activity.search.getError();
                    final Resources res = activity.getResources();
                    final String toastPrefix = error != StatusCode.CACHE_NOT_FOUND ? LocalizationUtils.getString(R.string.err_dwld_details_failed) + " " : "";

                    if (error == StatusCode.PREMIUM_ONLY) {
                        SimpleDialog.of(activity).setTitle(R.string.cache_status_premium).setMessage(R.string.err_detail_premium_log_found).setPositiveButton(TextParam.id(R.string.cache_menu_visit)).confirm(() -> {
                            LogCacheActivity.startForCreate(activity, activity.geocode);
                            finishActivity();
                        }, this::finishActivity);

                        dismissProgress();

                    } else {
                        activity.showToast(toastPrefix + error.getErrorString());
                        dismissProgress();
                        finishActivity();
                    }
                    return;
                }

                updateStatusMsg(LocalizationUtils.getString(R.string.cache_dialog_loading_details_status_render));

                // Data loaded, we're ready to show it!
                activity.notifyDataSetChanged();
            }
        }

        private void updateStatusMsg(final String msg) {
            final CacheDetailActivity activity = (CacheDetailActivity) activityRef.get();
            if (activity == null) {
                return;
            }
            setProgressMessage(LocalizationUtils.getString(R.string.cache_dialog_loading_details)
                    + "\n\n"
                    + msg);
        }

        @Override
        public void handleDispose() {
            finishActivity();
        }

    }

    private void notifyDataSetChanged() {
        // This might get called asynchronous when the activity is shut down
        if (isFinishing()) {
            return;
        }

        if (search == null) {
            return;
        }

        cache = search.getFirstCacheFromResult(LoadFlags.LOAD_ALL_DB_ONLY);

        if (cache == null) {
            progress.dismiss();
            showToast(LocalizationUtils.getString(R.string.err_detail_cache_find_some));
            finish();
            return;
        }

        // allow cache to notify CacheDetailActivity when it changes so it can be reloaded
        cache.setChangeNotificationHandler(new ChangeNotificationHandler(this));

        setCacheTitleBar(cache);
        setIsContentRefreshable(cache.supportsRefresh());

        // reset imagesList so Images view page will be redrawn
        imageGallery = null;
        imageGalleryLoading = null;
        setOrderedPages(getOrderedPages());
        reinitializeViewPager();

        // rendering done! remove progress popup if any there
        invalidateOptionsMenuCompatible();
        progress.dismiss();

        Settings.addCacheToHistory(cache.getGeocode());

        if (pendingPersonalNoteImageUris != null) {
            final List<Uri> imageUris = pendingPersonalNoteImageUris;
            pendingPersonalNoteImageUris = null;
            addPersonalNoteImages(imageUris);
        }

        if (CacheDetailActivity.this.restartSpeechService) {
            SpeechService.toggleService(this, cache.getCoords());
            CacheDetailActivity.this.restartSpeechService = false;
        }
    }

    /**
     * Tries to navigate to the {@link Geocache} of this activity using the default navigation tool.
     */
    @Override
    public void startDefaultNavigation() {
        NavigationAppFactory.startDefaultNavigationApplication(1, this, cache);
    }

    /**
     * Tries to navigate to the {@link Geocache} of this activity using the second default navigation tool.
     */
    @Override
    public void startDefaultNavigation2() {
        NavigationAppFactory.startDefaultNavigationApplication(2, this, cache);
    }

    /**
     * Wrapper for the referenced method in the xml-layout.
     */
    public void goDefaultNavigation(@SuppressWarnings("unused") final View view) {
        startDefaultNavigation();
    }

    /**
     * referenced from XML view
     */
    public void showNavigationMenu(@SuppressWarnings("unused") final View view) {
        NavigationAppFactory.showNavigationMenu(this, cache, null, null, true, true, 0);
    }

    public static void startActivity(final Context context, final String geocode, final boolean forceWaypointsPage) {
        final Intent detailIntent = new Intent(context, CacheDetailActivity.class);
        detailIntent.putExtra(Intents.EXTRA_GEOCODE, geocode);
        detailIntent.putExtra(EXTRA_FORCE_WAYPOINTSPAGE, forceWaypointsPage);
        context.startActivity(detailIntent);
    }

    public static void startActivityForEditNote(final Context context, final String geocode) {
        final Intent detailIntent = new Intent(context, CacheDetailActivity.class);
        detailIntent.putExtra(Intents.EXTRA_GEOCODE, geocode);
        detailIntent.putExtra(EXTRA_EDIT_PERSONALNOTE, true);
        context.startActivity(detailIntent);
    }

    public static void startActivity(final Context context, final String geocode) {
        startActivity(context, geocode, false);
    }

    /**
     * Enum of all possible pages with methods to get the view and a title.
     */
    public enum Page {
        DETAILS(R.string.detail),
        DESCRIPTION(R.string.cache_description),
        LOGS(R.string.cache_logs),
        LOGSFRIENDS(R.string.cache_logs_friends_and_own),
        WAYPOINTS(R.string.cache_waypoints),
        INVENTORY(R.string.cache_inventory),
        IMAGEGALLERY(R.string.cache_images),
        VARIABLES(R.string.cache_variables),
        ;

        private final int titleStringId;
        public final long id;

        Page(final int titleStringId) {
            this.titleStringId = titleStringId;
            this.id = ordinal();
        }

        static Page find(final long pageId) {
            for (Page page : Page.values()) {
                if (page.id == pageId) {
                    return page;
                }
            }
            return null;
        }
    }

    @Override
    public void pullToRefreshActionTrigger() {
        refreshCache();
    }

    private void refreshCache() {
        if (ProgressBarDisposableHandler.isInProgress(this) || progress.isShowing()) {
            showToast(LocalizationUtils.getString(R.string.err_detail_still_working));
            return;
        }

        if (!Network.isConnected()) {
            showToast(LocalizationUtils.getString(R.string.err_server_general));
            return;
        }

        final RefreshCacheHandler refreshCacheHandler = new RefreshCacheHandler(this);
        refreshCacheHandler.showProgress();

        cache.refresh(refreshCacheHandler, AndroidRxUtils.refreshScheduler);
    }

    private void dropCache() {
        if (ProgressBarDisposableHandler.isInProgress(this) || progress.isShowing()) {
            showToast(LocalizationUtils.getString(R.string.err_detail_still_working));
            return;
        }
        final ChangeNotificationHandler handler = new ChangeNotificationHandler(this);
        handler.showProgress();
        cache.drop(handler);
    }

    private void dropUserdefinedWaypoints() {
        if (null != cache && cache.hasUserdefinedWaypoints()) {
            String info = LocalizationUtils.getString(R.string.cache_delete_userdefined_waypoints_confirm);
            if (!cache.isPreventWaypointsFromNote()) {
                info += "\n\n" + LocalizationUtils.getString(R.string.cache_delete_userdefined_waypoints_note);
            }
            SimpleDialog.of(this).setTitle(R.string.cache_delete_userdefined_waypoints).setMessage(TextParam.text(info)).confirm(() -> {
                for (Waypoint waypoint : new LinkedList<>(cache.getWaypoints())) {
                    if (waypoint.isUserDefined()) {
                        cache.deleteWaypoint(waypoint);
                    }
                }
                if (cache.addCacheArtefactsFromNotes()) {
                    Schedulers.io().scheduleDirect(this::saveAndNotify);
                }
                ActivityMixin.showShortToast(this, R.string.cache_delete_userdefined_waypoints_success);
                invalidateOptionsMenu();
                reinitializePage(Page.WAYPOINTS.id);
            });
        }
    }

    private void changeDescriptionStyle() {
        final SimpleDialog.ItemSelectModel<HtmlStyle> model = new SimpleDialog.ItemSelectModel<>();
        model
            .setItems(Arrays.asList(HtmlStyle.values()))
            .setDisplayMapper((l) -> TextParam.text(l.getTitle()))
            .setSelectedItems(Collections.singleton(descriptionStyle))
            .setChoiceMode(SimpleItemListModel.ChoiceMode.SINGLE_RADIO);
        SimpleDialog.of(this).setTitle(R.string.cache_menu_change_description_style)
                .selectSingle(model, ds -> {
                    descriptionStyle = ds;
                    reinitializePage(Page.DESCRIPTION.id);
                });

    }

    private void dropGeneratedWaypoints() {
        if (null != cache && cache.hasGeneratedWaypoints()) {
            final String info = LocalizationUtils.getString(R.string.cache_delete_generated_waypoints_confirm);
            SimpleDialog.of(this).setTitle(R.string.cache_delete_generated_waypoints).setMessage(TextParam.text(info)).confirm(() -> {
                for (Waypoint waypoint : new LinkedList<>(cache.getWaypoints())) {
                    if (waypoint.getWaypointType() == WaypointType.GENERATED) {
                        cache.deleteWaypoint(waypoint);
                    }
                }
                ActivityMixin.showShortToast(this, R.string.cache_delete_generated_waypoints_success);
                invalidateOptionsMenu();
                reinitializePage(Page.WAYPOINTS.id);
            });
        }
    }

    private void setWaypointsOfWaypointTypesToVisited() {
        final List<Waypoint> waypoints = cache.getSortedWaypointList();
        if (waypoints.isEmpty()) {
            return;
        }

        final Set<WaypointType> lastSelectedWaypointTypes = Settings.getLastSelectedVisitedWaypointTypes();
        final Set<WaypointType> selectableWaypointTypes = Waypoint.getWaypointTypes(waypoints);
        final SimpleDialog.ItemSelectModel<WaypointType> model = new SimpleDialog.ItemSelectModel<>();
        model.setItems(selectableWaypointTypes)
                .setChoiceMode(SimpleItemListModel.ChoiceMode.MULTI_CHECKBOX)
                .setSelectedItems(lastSelectedWaypointTypes)
                .setDisplayMapper((wpType) -> TextParam.text(wpType.getL10n()));

        SimpleDialog.of(this).setTitle(R.string.cache_select_waypoint_types)
                .selectMultiple(model, selectedWpTypeSet -> {
                    // still remember currently not available waypoint types
                    lastSelectedWaypointTypes.removeAll(selectableWaypointTypes);
                    lastSelectedWaypointTypes.addAll(selectedWpTypeSet);
                    Settings.setLastSelectedVisitedWaypointTypes(lastSelectedWaypointTypes);

                    int wpCount = 0;
                    for (Waypoint waypoint : new LinkedList<>(cache.getWaypoints())) {
                        final WaypointType wpType = waypoint.getWaypointType();
                        if (selectedWpTypeSet.contains(wpType)) {
                            waypoint.setVisited(true);
                            wpCount++;
                        }
                    }

                    saveAndNotify();
                    ActivityMixin.showShortToast(this, LocalizationUtils.getPlural(R.plurals.cache_waypoints_marked_as_visited_success, wpCount));
                    invalidateOptionsMenu();
                    reinitializePage(Page.WAYPOINTS.id);
                });
    }

    private void storeCache(final boolean fastStoreOnLastSelection) {
        if (ProgressBarDisposableHandler.isInProgress(this) || progress.isShowing()) {
            showToast(LocalizationUtils.getString(R.string.err_detail_still_working));
            return;
        }

        if (Settings.getChooseList() || cache.isOffline()) {
            // let user select list to store cache in
            new StoredList.UserInterface(this).promptForMultiListSelection(R.string.lists_title,
                    this::storeCacheInLists, true, cache.getLists(), fastStoreOnLastSelection);
        } else {
            storeCacheInLists(Collections.singleton(StoredList.STANDARD_LIST_ID));
        }
    }

    private void moveCache() {
        if (ProgressBarDisposableHandler.isInProgress(this) || progress.isShowing()) {
            showToast(LocalizationUtils.getString(R.string.err_detail_still_working));
            return;
        }

        new MoveToListAndRemoveFromOthersCommand(CacheDetailActivity.this, cache) {

            @Override
            protected void onFinished() {
                CacheInfoBoxes.updateCacheListsAndMatchingFilters(CacheDetailActivity.this.findViewById(R.id.cache_offlinebox),
                        cache, CacheDetailActivity.this);
            }
        }.execute();
    }

    private void storeCacheInLists(final Set<Integer> selectedListIds) {
        if (cache.isOffline()) {
            // cache already offline, just add to another list
            DataStore.saveLists(Collections.singletonList(cache), selectedListIds);
            new StoreCacheHandler(CacheDetailActivity.this).sendEmptyMessage(DisposableHandler.DONE);
        } else {
            storeCache(selectedListIds);
        }
    }

    private static final class CheckboxHandler extends ProgressButtonDisposableHandler {
        private final WeakReference<DetailsViewCreator> creatorRef;
        private final WeakReference<CacheDetailActivity> activityWeakReference;

        CheckboxHandler(final DetailsViewCreator creator, final CacheDetailActivity activity) {
            super(activity);
            creatorRef = new WeakReference<>(creator);
            activityWeakReference = new WeakReference<>(activity);
        }

        @Override
        public void handleRegularMessage(final Message message) {
            final DetailsViewCreator creator = creatorRef.get();
            if (creator != null) {
                super.handleRegularMessage(message);
                creator.updateWatchlistBox();
                creator.updateFavPointBox();
            }
        }
    }

    /**
     * Creator for details-view.
     * <br>
     * TODO: Extract inner class to own file for a better overview. Same might apply to all other view creators.
     */
    public static class DetailsViewCreator extends TabbedViewPagerFragment<CachedetailDetailsPageBinding> {
        private static final String STATE_COORDINATE_FORMAT_POSITION = "coordinateFormatPosition";
        private CacheDetailsCreator.NameValueLine favoriteLine;
        private Geocache cache;
        private int coordinateFormatPosition = 0;

        @Override
        public void onCreate(final Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            if (savedInstanceState != null) {
                coordinateFormatPosition = savedInstanceState.getInt(STATE_COORDINATE_FORMAT_POSITION, 0);
            }
        }

        @Override
        public void onSaveInstanceState(@NonNull final Bundle outState) {
            super.onSaveInstanceState(outState);
            outState.putInt(STATE_COORDINATE_FORMAT_POSITION, coordinateFormatPosition);
        }

        @Override
        public CachedetailDetailsPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
            return CachedetailDetailsPageBinding.inflate(inflater, container, false);
        }

        @Override
        public long getPageId() {
            return Page.DETAILS.id;
        }

        @Override
        // splitting up that method would not help improve readability
        @SuppressWarnings({"PMD.NPathComplexity", "PMD.ExcessiveMethodLength"})
        public void setContent() {
            // retrieve activity and cache - if either of them is null, something's really wrong!
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null) {
                return;
            }
            // extra logging for #18991
            Log.e("uiMode activity=" + (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK));

            cache = activity.getCache();
            if (cache == null) {
                return;
            }
            binding.getRoot().setVisibility(View.VISIBLE);

            // Reference to the details list and favorite line, so that the helper-method can access them without an additional argument
            final CacheDetailsCreator details = new CacheDetailsCreator(activity, binding.detailsList);

            // cache name (full name), may be editable
            // Not using colored cache names at this place to have at least one place without any formatting to support visually impaired users
            final TextView cachename = details.add(R.string.cache_name, cache.getName()).valueView;
            details.addShareAction(cachename);
            if (cache.supportsNamechange()) {
                cachename.setOnClickListener(v -> Dialogs.input(activity, LocalizationUtils.getString(R.string.cache_name_set), cache.getName(), LocalizationUtils.getString(R.string.caches_sort_name), name -> {
                    cachename.setText(name);
                    cache.setName(name);
                    CacheDetailActivity.saveAndNotify(getContext(), cache, LoadFlags.SAVE_ALL);
                    ViewUtils.showShortToast(activity, R.string.cache_name_updated);
                }));
            }

            details.add(R.string.cache_type, cache.getType().getL10n());
            if (cache.getType() == CacheType.ADVLAB) {
                details.addAlcMode(cache);
            }
            details.addSize(cache);
            details.addShareAction(details.add(R.string.cache_geocode, cache.getShortGeocode()).valueView);
            details.addCacheState(cache);

            activity.cacheDistanceView = details.addDistance(cache, activity.cacheDistanceView);

            details.addDifficulty(cache);
            details.addTerrain(cache);
            details.addRating(cache);

            // favorite count
            favoriteLine = details.add(R.string.cache_favorite, "");

            details.addBetterCacher(cache);

            // own rating
            if (cache.getMyVote() > 0) {
                details.addStars(R.string.cache_own_rating, cache.getMyVote());
            }

            // cache author
            if (StringUtils.isNotBlank(cache.getOwnerDisplayName()) || StringUtils.isNotBlank(cache.getOwnerUserId())) {
                final TextView ownerView = details.add(R.string.cache_owner, "").valueView;
                if (StringUtils.isNotBlank(cache.getOwnerDisplayName())) {
                    ownerView.setText(cache.getOwnerDisplayName(), TextView.BufferType.SPANNABLE);
                } else { // OwnerReal guaranteed to be not blank based on above
                    ownerView.setText(cache.getOwnerUserId(), TextView.BufferType.SPANNABLE);
                }
                ownerView.setOnClickListener(UserClickListener.forOwnerOf(cache));
            }

            // hidden or event date
            final TextView hiddenView = details.addHiddenDate(cache);
            if (hiddenView != null) {
                details.addShareAction(hiddenView);
                if (cache.isEventCache()) {
                    hiddenView.setOnClickListener(v -> CalendarUtils.openCalendar(activity, cache.getHiddenDate()));
                }
            }

            // cache location
            if (StringUtils.isNotBlank(cache.getLocation())) {
                details.add(R.string.cache_location, cache.getLocation());
            }

            // cache coordinates
            final CoordinatesFormatSwitcher coordinateSwitcher = details.addCoordinates(cache.getCoords(), coordinateFormatPosition);
            if (coordinateSwitcher != null) {
                coordinateSwitcher.setOnPositionChangedListener(position -> coordinateFormatPosition = position);
            }

            // Latest logs
            details.addLatestLogs(cache);

            // cache attributes
            CacheInfoBoxes.updateAttributes(cache, binding.attributesBox, binding.attributesGrid, activity);

            // list and matching filters
            CacheInfoBoxes.updateOfflineBox(binding.getRoot(), cache, new RefreshCacheClickListener(), new DropCacheClickListener(),
                    new StoreCacheClickListener(), null, new MoveCacheClickListener(), new StoreCacheClickListener());
            CacheInfoBoxes.updateCacheListsAndMatchingFilters(binding.getRoot(), cache, activity);

            // watchlist
            binding.addToWatchlist.setOnClickListener(new AddToWatchlistClickListener());
            binding.removeFromWatchlist.setOnClickListener(new RemoveFromWatchlistClickListener());
            updateWatchlistBox();

            // internal WIG player, WhereYouGo, ChirpWolf, Adventure Lab
            CacheInfoBoxes.updateWherigoBox(cache, activity, binding.playInCgeo, binding.wherigoBox, binding.wherigoText);
            CacheInfoBoxes.updateChirpWolfBox(cache, activity, binding.sendToChirp, binding.chirpBox, binding.chirpText);
            CacheInfoBoxes.updateALCBox(cache, activity, binding.sendToAlc, binding.alcBox, binding.alcText);

            // favorite points
            binding.addToFavpoint.setOnClickListener(new FavoriteAddClickListener());
            binding.removeFromFavpoint.setOnClickListener(new FavoriteRemoveClickListener());
            updateFavPointBox();

            // data license
            final IConnector connector = ConnectorFactory.getConnector(cache);
            final String license = connector.getLicenseText(cache);
            if (StringUtils.isNotBlank(license)) {
                binding.licenseBox.setVisibility(View.VISIBLE);
                binding.license.setText(HtmlCompat.fromHtml(license, HtmlCompat.FROM_HTML_MODE_LEGACY), BufferType.SPANNABLE);
                binding.license.setClickable(true);
                binding.license.setMovementMethod(AnchorAwareLinkMovementMethod.getInstance());
            } else {
                binding.licenseBox.findViewById(R.id.license_box).setVisibility(View.GONE);
            }
        }

        private class StoreCacheClickListener implements View.OnClickListener, View.OnLongClickListener {
            @Override
            public void onClick(final View arg0) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    activity.storeCache(false);
                }
            }

            @Override
            public boolean onLongClick(final View v) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    activity.storeCache(true);
                }
                return true;
            }
        }

        private class MoveCacheClickListener implements OnLongClickListener {
            @Override
            public boolean onLongClick(final View v) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    activity.moveCache();
                }
                return true;
            }
        }

        private class DropCacheClickListener implements View.OnClickListener {
            @Override
            public void onClick(final View arg0) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    activity.dropCache();
                }
            }
        }

        private class RefreshCacheClickListener implements View.OnClickListener {
            @Override
            public void onClick(final View arg0) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    activity.refreshCache();
                }
            }
        }

        /**
         * Abstract Listener for add / remove buttons for watchlist
         */
        private abstract class AbstractPropertyListener implements View.OnClickListener {
            private final ProgressButtonDisposableHandler handler;
            protected MaterialButton button;

            AbstractPropertyListener() {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                handler = new CheckboxHandler(DetailsViewCreator.this, activity);
            }

            public void doExecute(final Action1<ProgressButtonDisposableHandler> action) {
                final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
                if (activity != null) {
                    if (ProgressBarDisposableHandler.isInProgress(activity) || activity.progress.isShowing()) {
                        activity.showToast(LocalizationUtils.getString(R.string.err_detail_still_working));
                        return;
                    }
                    handler.showProgress(button);
                }
                AndroidRxUtils.networkScheduler.scheduleDirect(() -> action.call(handler));
            }
        }

        /**
         * Listener for "add to watchlist" button
         */
        private class AddToWatchlistClickListener extends AbstractPropertyListener {

            @Override
            public void onClick(final View arg0) {
                button = (MaterialButton) arg0;
                doExecute(DetailsViewCreator.this::watchListAdd);
            }
        }

        /**
         * Listener for "remove from watchlist" button
         */
        private class RemoveFromWatchlistClickListener extends AbstractPropertyListener {
            @Override
            public void onClick(final View arg0) {
                button = (MaterialButton) arg0;
                doExecute(DetailsViewCreator.this::watchListRemove);
            }
        }

        /**
         * Add this cache to the watchlist of the user
         */
        private void watchListAdd(final ProgressButtonDisposableHandler handler) {
            final WatchListCapability connector = (WatchListCapability) ConnectorFactory.getConnector(cache);
            if (connector.addToWatchlist(cache)) {
                handler.sendTextMessage(MESSAGE_SUCCEEDED, R.string.cachedetails_progress_watch);
            } else {
                handler.sendTextMessage(MESSAGE_FAILED, R.string.err_watchlist_failed);
            }
        }

        /**
         * Remove this cache from the watchlist of the user
         */
        private void watchListRemove(final ProgressButtonDisposableHandler handler) {
            final WatchListCapability connector = (WatchListCapability) ConnectorFactory.getConnector(cache);
            if (connector.removeFromWatchlist(cache)) {
                handler.sendTextMessage(MESSAGE_SUCCEEDED, R.string.cachedetails_progress_unwatch);
            } else {
                handler.sendTextMessage(MESSAGE_FAILED, R.string.err_watchlist_failed);
            }
        }

        /**
         * Add this cache to the favorite list of the user
         */
        private void favoriteAdd(final ProgressButtonDisposableHandler handler) {
            final IFavoriteCapability connector = (IFavoriteCapability) ConnectorFactory.getConnector(cache);
            if (connector.addToFavorites(cache)) {
                handler.sendTextMessage(MESSAGE_SUCCEEDED, R.string.cachedetails_progress_favorite);
            } else {
                handler.sendTextMessage(MESSAGE_FAILED, R.string.err_favorite_failed);
            }
        }

        /**
         * Remove this cache to the favorite list of the user
         */
        private void favoriteRemove(final ProgressButtonDisposableHandler handler) {
            final IFavoriteCapability connector = (IFavoriteCapability) ConnectorFactory.getConnector(cache);
            if (connector.removeFromFavorites(cache)) {
                handler.sendTextMessage(MESSAGE_SUCCEEDED, R.string.cachedetails_progress_unfavorite);
            } else {
                handler.sendTextMessage(MESSAGE_FAILED, R.string.err_favorite_failed);
            }
        }

        /**
         * Listener for "add to favorites" button
         */
        private class FavoriteAddClickListener extends AbstractPropertyListener {
            @Override
            public void onClick(final View arg0) {
                button = (MaterialButton) arg0;
                doExecute(DetailsViewCreator.this::favoriteAdd);
            }
        }

        /**
         * Listener for "remove from favorites" button
         */
        private class FavoriteRemoveClickListener extends AbstractPropertyListener {
            @Override
            public void onClick(final View arg0) {
                button = (MaterialButton) arg0;
                doExecute(DetailsViewCreator.this::favoriteRemove);
            }
        }

        /**
         * Show/hide buttons, set text in watchlist box
         */
        private void updateWatchlistBox() {
            final boolean supportsWatchList = cache.supportsWatchList();
            binding.watchlistBox.setVisibility(supportsWatchList ? View.VISIBLE : View.GONE);
            if (!supportsWatchList) {
                return;
            }

            final int watchListCount = cache.getWatchlistCount();

            if (cache.isOnWatchlist() || cache.isOwner()) {
                binding.addToWatchlist.setVisibility(View.GONE);
                binding.removeFromWatchlist.setVisibility(View.VISIBLE);
                if (watchListCount != -1) {
                    binding.watchlistText.setText(LocalizationUtils.getString(R.string.cache_watchlist_on_extra, watchListCount));
                } else {
                    binding.watchlistText.setText(R.string.cache_watchlist_on);
                }
            } else {
                binding.addToWatchlist.setVisibility(View.VISIBLE);
                binding.removeFromWatchlist.setVisibility(View.GONE);
                if (watchListCount != -1) {
                    binding.watchlistText.setText(LocalizationUtils.getString(R.string.cache_watchlist_not_on_extra, watchListCount));
                } else {
                    binding.watchlistText.setText(R.string.cache_watchlist_not_on);
                }
            }

            // the owner of a cache has it always on his watchlist. Adding causes an error
            if (cache.isOwner()) {
                binding.addToWatchlist.setEnabled(false);
                binding.addToWatchlist.setVisibility(View.GONE);
                binding.removeFromWatchlist.setEnabled(false);
                binding.removeFromWatchlist.setVisibility(View.GONE);
            }
        }

        /**
         * Show/hide buttons, set text in favorite line and box
         */
        private void updateFavPointBox() {
            final int favCount = cache.getFavoritePoints();
            if (favCount < 0 || cache.isEventCache()) {
                favoriteLine.layout.setVisibility(View.GONE);
            } else {
                favoriteLine.layout.setVisibility(View.VISIBLE);

                final int findsCount = cache.getFindsCount();
                if (findsCount <= 0) {
                    favoriteLine.valueView.setText(LocalizationUtils.getPlainString(R.string.favorite_count, favCount));
                } else {
                    favoriteLine.valueView.setText(LocalizationUtils.getPlainString(R.string.favorite_count_percent, favCount, Math.min((float) (favCount * 100) / findsCount, 100.0f)));
                }
            }

            if (!cache.supportsFavoritePoints() || !cache.isFound()) {
                binding.favpointBox.setVisibility(View.GONE);
                return;
            }

            binding.favpointBox.setVisibility(View.VISIBLE);
            binding.addToFavpoint.setVisibility(cache.isFavorite() ? View.GONE : View.VISIBLE);
            binding.removeFromFavpoint.setVisibility(cache.isFavorite() ? View.VISIBLE : View.GONE);
            binding.favpointText.setText(cache.isFavorite() ? R.string.cache_favpoint_on : R.string.cache_favpoint_not_on);
        }
    }

    public static class DescriptionViewCreator extends TabbedViewPagerFragment<CachedetailDescriptionPageBinding> {

        private static final int DESCRIPTION_MAX_SAFE_LENGTH = 50000;
        private static final int PERSONAL_NOTE_THUMBNAIL_SIZE_DP = 64;

        private enum ThumbnailState { NORMAL, BUSY, FAILED }

        private Geocache cache;
        // decode thumbnails with limited size (but some reserve for sharpness); full size stays available for viewer and offline storage
        private final ImageLoader personalNoteImageLoader = new ImageLoader(10, ViewUtils.dpToPixel(PERSONAL_NOTE_THUMBNAIL_SIZE_DP) * 2);

        @Override
        public CachedetailDescriptionPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
            return CachedetailDescriptionPageBinding.inflate(getLayoutInflater(), container, false);
        }

        @Override
        public long getPageId() {
            return Page.DESCRIPTION.id;
        }

        @Override
        public void onDestroyView() {
            personalNoteImageLoader.clear();
            super.onDestroyView();
        }

        /** rebuilds only the thumbnail strip, e.g. after an image was added or deleted */
        public void refreshPersonalNoteImages() {
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null || binding == null || activity.getCache() == null) {
                return;
            }
            cache = activity.getCache();
            final boolean hasImages = setPersonalNoteImages(activity);
            binding.personalnoteButtonSeparator.setVisibility(StringUtils.isNotBlank(cache.getPersonalNote()) || hasImages ? View.VISIBLE : View.GONE);
        }

        /**
         * shows the images attached to the personal note as a strip of thumbnails below the note text,
         * followed by images being attached. Returns whether the strip shows anything.
         */
        private boolean setPersonalNoteImages(@NonNull final CacheDetailActivity activity) {
            final List<Image> images = cache.getPersonalNoteImages();
            final List<NoteImageUpload> uploads = new ArrayList<>();
            for (final NoteImageUpload upload : activity.personalNoteImageUploads) {
                if (upload.geocode.equals(cache.getGeocode())) {
                    uploads.add(upload);
                }
            }
            binding.personalnoteImages.removeAllViews();
            if (images.isEmpty() && uploads.isEmpty()) {
                binding.personalnoteImagesScroll.setVisibility(View.GONE);
                return false;
            }
            binding.personalnoteImagesScroll.setVisibility(View.VISIBLE);

            final PersonalNoteCapability connector = ConnectorFactory.getConnectorAs(cache, PersonalNoteCapability.class);
            final boolean canEdit = connector != null && connector.canAddPersonalNoteImages(cache);
            personalNoteImageLoader.setCode(cache.getGeocode());
            for (int i = 0; i < images.size(); i++) {
                final Image image = images.get(i);
                final boolean deletable = canEdit && StringUtils.isNotBlank(image.serviceImageId);
                final boolean deleting = deletable && activity.personalNoteImagesDeleting.contains(image.serviceImageId);
                final ImageView thumbnail = addPersonalNoteThumbnail(activity, deleting ? ThumbnailState.BUSY : ThumbnailState.NORMAL);
                thumbnail.setContentDescription(LocalizationUtils.getString(R.string.cache_personal_note));
                final int pos = i;
                thumbnail.setOnClickListener(v -> ImageViewActivity.openImageView(activity, cache.getGeocode(), images, pos, null, deletable));
                if (deletable && !deleting) {
                    thumbnail.setOnLongClickListener(v -> {
                        activity.deletePersonalNoteImage(image);
                        return true;
                    });
                }
                loadPersonalNoteThumbnail(thumbnail, image.getUrl());
            }
            for (final NoteImageUpload upload : uploads) {
                final ImageView thumbnail = addPersonalNoteThumbnail(activity, upload.failed ? ThumbnailState.FAILED : ThumbnailState.BUSY);
                thumbnail.setContentDescription(LocalizationUtils.getString(upload.failed ? R.string.cache_personal_note_image_add_error : R.string.cache_personal_note_image_adding));
                if (upload.failed) {
                    thumbnail.setOnClickListener(v -> activity.dismissPersonalNoteImageUpload(upload));
                }
                loadPersonalNoteThumbnail(thumbnail, upload.uri.toString());
            }
            return true;
        }

        /** adds a thumbnail to the strip; while busy it shows a progress indicator, on failure an X */
        @NonNull
        private ImageView addPersonalNoteThumbnail(@NonNull final Context context, @NonNull final ThumbnailState state) {
            final int size = ViewUtils.dpToPixel(PERSONAL_NOTE_THUMBNAIL_SIZE_DP);
            final FrameLayout tile = new FrameLayout(context);
            final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd(ViewUtils.dpToPixel(4));
            tile.setLayoutParams(params);

            final ImageView thumbnail = new ImageView(context);
            thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tile.addView(thumbnail, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (state != ThumbnailState.NORMAL) {
                thumbnail.setAlpha(0.4f);
                final View indicator;
                if (state == ThumbnailState.BUSY) {
                    indicator = new ProgressBar(context);
                } else {
                    final ImageView failed = new ImageView(context);
                    failed.setImageResource(R.drawable.ic_menu_cancel);
                    indicator = failed;
                }
                tile.addView(indicator, new FrameLayout.LayoutParams(size / 2, size / 2, Gravity.CENTER));
            }
            binding.personalnoteImages.addView(tile);
            return thumbnail;
        }

        private void loadPersonalNoteThumbnail(@NonNull final ImageView thumbnail, @NonNull final String url) {
            personalNoteImageLoader.loadImage(url, data -> {
                if (data.bitmapDrawable != null) {
                    thumbnail.setImageDrawable(data.bitmapDrawable);
                    // camera photos may carry rotation/mirroring in their metadata, like in the image gallery
                    ViewOrientation.ofMetadata(data.metadata).applyToView(thumbnail);
                }
            });
        }

        @SuppressLint("ClickableViewAccessibility") // for binding.hint onTouchListener
        @Override
        // splitting up that method would not help improve readability
        @SuppressWarnings({"PMD.NPathComplexity", "PMD.ExcessiveMethodLength"})
        public void setContent() {
            // retrieve activity and cache - if either of them is null, something's really wrong!
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null) {
                return;
            }
            cache = activity.getCache();
            if (cache == null) {
                return;
            }
            binding.getRoot().setVisibility(View.VISIBLE);

            // load description
            reloadDescription(this.getActivity(), cache, true, 0, activity.descriptionStyle, null, null, null);

            //check for geochecker
            final String checkerUrl = CheckerUtils.getCheckerUrl(cache);
            binding.descriptionChecker.setVisibility(checkerUrl == null ? View.GONE : View.VISIBLE);
            if (checkerUrl != null) {
                binding.descriptionChecker.setOnClickListener(v -> openGeochecker(activity, cache));
                binding.descriptionCheckerButton.setOnClickListener(v -> openGeochecker(activity, cache));
            }

            // extra description
            final String geocode = cache.getGeocode();
            boolean hasExtraDescription = ALConnector.getInstance().canHandle(geocode); // could be generalized, but currently it's only AL
            if (hasExtraDescription) {
                final IConnector conn = ConnectorFactory.getConnector(geocode);
                if (conn != null) {
                    binding.extraDescriptionTitle.setText(conn.getName());
                    binding.extraDescription.setText(conn.getExtraDescription());
                } else {
                    hasExtraDescription = false;
                }
            }
            binding.extraDescriptionBox.setVisibility(hasExtraDescription ? View.VISIBLE : View.GONE);

            // cache personal note
            final boolean hasPersonalNoteImages = setPersonalNoteImages(activity);
            setPersonalNote(binding.personalnote, binding.personalnoteButtonSeparator, cache.getPersonalNote(), hasPersonalNoteImages);
            binding.personalnote.setMovementMethod(AnchorAwareLinkMovementMethod.getInstance());
            CacheDetailsCreator.addShareAction(activity, binding.personalnote);
            TooltipCompat.setTooltipText(binding.editPersonalnote, LocalizationUtils.getString(R.string.cache_personal_note_edit));
            binding.editPersonalnote.setOnClickListener(v -> editPersonalNote(cache, activity));
            binding.personalnote.setOnClickListener(v -> editPersonalNote(cache, activity));
            TooltipCompat.setTooltipText(binding.storewaypointsPersonalnote, LocalizationUtils.getString(R.string.cache_personal_note_storewaypoints));
            binding.storewaypointsPersonalnote.setOnClickListener(v -> {
                activity.storeWaypointsInPersonalNote(cache);
            });
            TooltipCompat.setTooltipText(binding.deleteewaypointsPersonalnote, LocalizationUtils.getString(R.string.cache_personal_note_removewaypoints));
            binding.deleteewaypointsPersonalnote.setOnClickListener(v -> {
                activity.removeWaypointsFromPersonalNote(cache);
            });
            binding.personalnoteVarsOutOfSync.setOnClickListener(v -> handleVariableOutOfSync());
            activity.adjustPersonalNoteVarsOutOfSyncButton(binding.personalnoteVarsOutOfSync);
            final PersonalNoteCapability connector = ConnectorFactory.getConnectorAs(cache, PersonalNoteCapability.class);
            if (connector != null && connector.canAddPersonalNoteImages(cache)) {
                binding.addPersonalnoteImage.setVisibility(View.VISIBLE);
                TooltipCompat.setTooltipText(binding.addPersonalnoteImage, LocalizationUtils.getString(R.string.cache_personal_note_image_from_storage));
                binding.addPersonalnoteImage.setOnClickListener(v -> activity.selectPersonalNoteImages(false));
                binding.addPersonalnotePhoto.setVisibility(View.VISIBLE);
                TooltipCompat.setTooltipText(binding.addPersonalnotePhoto, LocalizationUtils.getString(R.string.cache_personal_note_image_from_camera));
                binding.addPersonalnotePhoto.setOnClickListener(v -> activity.selectPersonalNoteImages(true));
            } else {
                binding.addPersonalnoteImage.setVisibility(View.GONE);
                binding.addPersonalnotePhoto.setVisibility(View.GONE);
            }
            if (connector != null && connector.canAddPersonalNote(cache)) {
                binding.uploadPersonalnote.setVisibility(View.VISIBLE);
                TooltipCompat.setTooltipText(binding.uploadPersonalnote, LocalizationUtils.getString(R.string.cache_personal_note_upload));
                binding.uploadPersonalnote.setOnClickListener(v -> activity.checkAndUploadPersonalNote(connector));
            } else {
                binding.uploadPersonalnote.setVisibility(View.GONE);
            }

            final List<Image> spoilerImages = cache.getFilteredSpoilers();
            final boolean hasSpoilerImages = CollectionUtils.isNotEmpty(spoilerImages);
            // cache hint and spoiler images
            if (StringUtils.isNotBlank(cache.getHint()) || hasSpoilerImages) {
                binding.hintBox.setVisibility(View.VISIBLE);
            } else {
                binding.hintBox.setVisibility(View.GONE);
            }

            if (StringUtils.isNotBlank(cache.getHint())) {
                if (TextUtils.containsHtml(cache.getHint())) {
                    binding.hint.setText(HtmlCompat.fromHtml(cache.getHint(), HtmlCompat.FROM_HTML_MODE_LEGACY, new HtmlImage(cache.getGeocode(), false, false, false), null), TextView.BufferType.SPANNABLE);
                } else {
                    binding.hint.setText(cache.getHint());
                }
                binding.hint.setMovementMethod(AnchorAwareLinkMovementMethod.getInstance());
                binding.hint.setVisibility(View.VISIBLE);
                if (Settings.getHintAsRot13()) {
                    binding.hint.setText(CryptUtils.rot13((Spannable) binding.hint.getText()));
                }
                // see #17399 and https://stackoverflow.com/questions/22653641/using-onclick-on-textview-with-selectable-text-how-to-avoid-double-click
                ViewUtils.setImplicitFocusOnTouch(binding.hint);
                final DecryptTextClickListener decryptListener = new DecryptTextClickListener(binding.hint);
                binding.hint.setOnClickListener(decryptListener);
                binding.hint.setClickable(true);
                binding.hintBox.setOnClickListener(decryptListener);
                binding.hintBox.setClickable(true);
                binding.hintBox.setOnLongClickListener(v -> {
                    ShareUtils.sharePlainText(activity, binding.hint.getText().toString());
                    return true;
                });

            } else {
                binding.hint.setVisibility(View.GONE);
                binding.hint.setClickable(false);
                binding.hint.setOnClickListener(null);
                binding.hintBox.setClickable(false);
                binding.hintBox.setOnClickListener(null);
            }


            if (hasSpoilerImages) {
                binding.hintSpoilerlink.setVisibility(View.VISIBLE);
                binding.hintSpoilerlink.setClickable(true);
                binding.hintSpoilerlink.setOnClickListener(arg0 -> {
                    final List<Image> sis = cache.getFilteredSpoilers();
                    if (cache == null || sis.isEmpty()) {
                        activity.showToast(LocalizationUtils.getString(R.string.err_detail_no_spoiler));
                        return;
                    }
                    ImageGalleryActivity.startActivity(activity, cache.getGeocode(), sis);
                });

                // if there is only a listing background image without other additional pictures, change the text to better explain the content.
                if (spoilerImages.size() == 1 && LocalizationUtils.getString(R.string.cache_image_background).equals(spoilerImages.get(0).title)) {
                    binding.hintSpoilerlink.setText(R.string.cache_image_background);
                } else {
                    binding.hintSpoilerlink.setText(R.string.cache_menu_spoilers);
                }
            } else {
                binding.hintSpoilerlink.setVisibility(View.GONE);
                binding.hintSpoilerlink.setClickable(true);
                binding.hintSpoilerlink.setOnClickListener(null);
            }

            //external translation
            TranslationUtils.registerTranslation(
                    getActivity(),
                    binding.descriptionTranslateExternalButton,
                    binding.descriptionTranslateExternal,
                    binding.descriptionTranslateExternalNote,
                    () -> getListingForTranslate(cache));

            //register for changes of variableslist -> state of variable sync may change
            cache.getVariables().addChangeListener(this, s -> activity.adjustPersonalNoteVarsOutOfSyncButton(binding.personalnoteVarsOutOfSync));

            final OfflineTranslateUtils.Status currentTranslationStatus = activity.translationStatus;
            if (currentTranslationStatus.checkRetranslation()) {
                currentTranslationStatus.setNotTranslated();
                translateListing();
            }
        }

        private void translateListing() {
            final CacheDetailActivity cda = (CacheDetailActivity) getActivity();
            final OfflineTranslateUtils.Language sourceLng = cda.translationStatus.getSourceLanguage();

            if (cda.translationStatus.isTranslated()) {
                cda.translationStatus.setNotTranslated();
                reloadDescription(cda, cache, true, 0, cda.descriptionStyle, null, null, null);
                restoreHint(cache);
                binding.descriptionTranslateNote.setText(LocalizationUtils.getString(R.string.translator_language_detected, sourceLng));
                return;
            }

            // Only the description counts towards progress; hint is translated on-demand when clicked.
            cda.translationStatus.startTranslation(1, cda, cda.findViewById(R.id.description_translate_button));

            OfflineTranslateUtils.getTranslator(cda, cda.translationStatus, sourceLng,
                unsupportedLng -> {
                    cda.translationStatus.abortTranslation();
                    binding.descriptionTranslateNote.setText(LocalizationUtils.getString(R.string.translator_language_unsupported, unsupportedLng));
                }, modelDownloading -> binding.descriptionTranslateNote.setText(R.string.translator_model_download_notification),
    translator -> {
                    if (null == translator) {
                        binding.descriptionTranslateNote.setText(R.string.translator_translation_initerror);
                        return;
                    }

                    final Consumer<Exception> errorConsumer = error -> {
                        binding.descriptionTranslateNote.setText(getResources().getText(R.string.translator_translation_error, error.getMessage()));
                        binding.descriptionTranslateButton.setEnabled(false);
                    };
                    reloadDescription(cda, cache, true, 0, cda.descriptionStyle, translator, cda.translationStatus, errorConsumer);
                    setHintTranslateOnClickListener(cache, translator);
                });
        }

        /**
         * Replaces the hint click listener so that the first click reveals the hint AND translates it,
         * and a subsequent click re-hides the hint (restoring the encrypted state while keeping the
         * translate-on-click behaviour active).
         */
        private void setHintTranslateOnClickListener(final Geocache cache, final ITranslatorImpl translator) {
            if (StringUtils.isBlank(cache.getHint())) {
                return;
            }
            final boolean[] hintRevealed = {false};
            final View.OnClickListener listener = v -> {
                if (!hintRevealed[0]) {
                    hintRevealed[0] = true;
                    // Decode rot13 if the hint is currently shown encrypted (rot13 is self-inverse)
                    final String hintPlain = Settings.getHintAsRot13()
                            ? CryptUtils.rot13(binding.hint.getText().toString())
                            : binding.hint.getText().toString();
                    translator.translate(hintPlain,
                            translated -> binding.hint.setText(translated),
                            e -> binding.hint.setText(hintPlain)); // show plain text on translation error
                } else {
                    hintRevealed[0] = false;
                    resetHintText(cache); // re-hide (restore encrypted/original state), keep this listener
                }
            };
            binding.hint.setOnClickListener(listener);
            binding.hintBox.setOnClickListener(listener);
            if (!Settings.getHintAsRot13()) {
                final String hintPlain = binding.hint.getText().toString();
                translator.translate(hintPlain, translated -> binding.hint.setText(translated), e -> binding.hint.setText(hintPlain));
            }
        }

        /** Resets the hint text to the original cache value, re-applying rot13 if configured. */
        private void resetHintText(final Geocache cache) {
            if (TextUtils.containsHtml(cache.getHint())) {
                binding.hint.setText(HtmlCompat.fromHtml(cache.getHint(), HtmlCompat.FROM_HTML_MODE_LEGACY, new HtmlImage(cache.getGeocode(), false, false, false), null), TextView.BufferType.SPANNABLE);
            } else {
                binding.hint.setText(cache.getHint());
            }
            if (Settings.getHintAsRot13()) {
                binding.hint.setText(CryptUtils.rot13((Spannable) binding.hint.getText()));
            }
        }

        /** Resets hint text and restores the standard decrypt-only click listener (used when undoing translation). */
        private void restoreHint(final Geocache cache) {
            if (StringUtils.isBlank(cache.getHint())) {
                return;
            }
            resetHintText(cache);
            final DecryptTextClickListener decryptListener = new DecryptTextClickListener(binding.hint);
            binding.hint.setOnClickListener(decryptListener);
            binding.hintBox.setOnClickListener(decryptListener);
        }

        @Override
        public void onDestroy() {
            super.onDestroy();
            if (cache != null && cache.getVariables() != null) {
                cache.getVariables().removeChangeListener(this);
            }
        }


        private void handleVariableOutOfSync() {
            final Map<String, Pair<String, String>> diff = cache.getVariableDifferencesFromUserNotes();
            if (diff.isEmpty()) {
                return;
            }
            final List<ImmutableTriple<String, String, String>> items = CollectionStream.of(diff.entrySet())
                    .map(e -> new ImmutableTriple<>(e.getKey(), e.getValue().first, e.getValue().second)).toList();
            TextUtils.sortListLocaleAware(items, i -> i.left);

            final SimpleDialog.ItemSelectModel<ImmutableTriple<String, String, String>> model = new SimpleDialog.ItemSelectModel<>();
            model.setItems(items).setDisplayMapper((i) -> TextParam.id(R.string.cache_personal_note_vars_out_of_sync_line, i.left, i.middle, i.right));
            SimpleDialog.of(getActivity()).setTitle(TextParam.id(R.string.cache_personal_note_vars_out_of_sync_dialog_title))
                    .setMessage(TextParam.id(R.string.cache_personal_note_vars_out_of_sync_title))
                    .selectMultiple(model, sel -> {
                           final Map<String, String> toChange = new HashMap<>();
                           for (ImmutableTriple<String, String, String> e : sel) {
                               toChange.put(e.left, e.middle);
                           }
                           cache.changeVariables(toChange);
                        ((CacheDetailActivity) getActivity()).adjustPersonalNoteVarsOutOfSyncButton(binding.personalnoteVarsOutOfSync);
                    });
        }

        /** re-renders the caches Listing (=description) in background and fills in the result. Includes handling of too long listings */
        private void reloadDescription(final Activity activity, final Geocache cache, final boolean restrictLength, final int initialScroll, final HtmlStyle descriptionStyle,
                           final ITranslatorImpl translator, final OfflineTranslateUtils.Status status, final Consumer<Exception> errorConsumer) {
            binding.descriptionRenderFully.setVisibility(View.GONE);
            binding.description.setText(TextUtils.setSpan(LocalizationUtils.getString(translator != null ? R.string.cache_description_translating_and_rendering : R.string.cache_description_rendering), new StyleSpan(Typeface.ITALIC)));
            binding.description.setVisibility(View.VISIBLE);
            AndroidRxUtils.computationScheduler.scheduleDirect(() ->
                    createDescriptionContent(activity, cache, restrictLength, binding.description, descriptionStyle, translator, status, p -> {
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            return;
                        }
                        displayDescription(activity, cache, p.first, binding.description);
                        if (translator != null) {
                            binding.descriptionTranslateNote.setText(LocalizationUtils.getString(R.string.translator_translation_success, status.getSourceLanguage()));
                        }

                        if (status == null || Strings.CS.equals(status.getSourceLanguage().getCode(), OfflineTranslateUtils.LANGUAGE_INVALID)) {
                            OfflineTranslateUtils.initializeListingTranslatorInTabbedViewPagerActivity((CacheDetailActivity) getActivity(), binding.descriptionTranslate, binding.description.getText().toString() + " " + binding.hint.getText().toString(), this::translateListing);
                        }

                        // we need to use post, so that the textview is layouted before scrolling gets called
                        if (((CacheDetailActivity) activity).lastActionWasEditNote) {
                            ((CacheDetailActivity) activity).scrollToBottom();
                        } else if (initialScroll != 0) {
                            binding.detailScroll.post(() -> binding.detailScroll.setScrollY(initialScroll));
                        }
                        if (p.second) {
                            binding.descriptionRenderFully.post(() -> {
                                binding.descriptionRenderFully.setVisibility(View.VISIBLE);
                                binding.descriptionRenderFully.setOnClickListener(v -> reloadDescription(activity, cache, false, binding.detailScroll.getScrollY(), descriptionStyle, translator, status, errorConsumer));
                            });
                        } else {
                            ((CacheDetailActivity) activity).lastActionWasEditNote = false;
                        }
                    }, errorConsumer)
            );
        }

        /** displays given description into listing textview */
        @MainThread
        private static void displayDescription(final Activity activity, final Geocache cache, final CharSequence renderedDescription, final TextView descriptionView) {
            try {
                displayDescriptionHelper(activity, cache, renderedDescription, descriptionView);
                descriptionView.setMovementMethod(AnchorAwareLinkMovementMethod.getInstance());
                if (cache.supportsDescriptionchange()) {
                    descriptionView.setOnClickListener(v ->
                            Dialogs.input(activity, LocalizationUtils.getString(R.string.cache_description_set), cache.getDescription(), "Description", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_NORMAL | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 5, 10, description -> {
                                displayDescriptionHelper(activity, cache, description, descriptionView);
                                cache.setDescription(description);
                                saveAndNotify(activity, cache, LoadFlags.SAVE_ALL);
                                ViewUtils.showShortToast(activity, R.string.cache_description_updated);
                            }));
                } else {
                    descriptionView.setOnClickListener(null);
                }
                ViewUtils.setImplicitFocusOnTouch(descriptionView);
            } catch (final RuntimeException ex) {
                Log.e("Problem with description", ex);
                ActivityMixin.showToast(activity, R.string.err_load_descr_failed);
            }
        }

        private static void displayDescriptionHelper(final Activity activity, final Geocache cache, final CharSequence renderedDescription, final TextView descriptionView) {
            if (useMarkdown(cache)) {
                final Markwon md = MarkdownUtils.create(activity);
                md.setMarkdown(descriptionView, renderedDescription.toString());
            } else {
                descriptionView.setText(renderedDescription, TextView.BufferType.SPANNABLE);
            }
        }

        private static boolean useMarkdown(final Geocache cache) {
            return cache != null && InternalConnector.getInstance().canHandle(cache.getGeocode());
        }

        /** CALL IN BACKGROUND ONLY! Renders cache description into an Editable. */
        // splitting up that method would not help improve readability
        @SuppressWarnings({"PMD.NPathComplexity", "PMD.ExcessiveMethodLength"})
        @WorkerThread
        private static void createDescriptionContent(final Activity activity, final Geocache cache, final boolean restrictLength, final TextView descriptionView, final HtmlStyle descriptionStyle,
            final ITranslatorImpl translator, final OfflineTranslateUtils.Status status, final Consumer<Pair<CharSequence, Boolean>> successConsumer, final Consumer<Exception> errorConsumer) {
            String descriptionText = getDescriptionText(cache);

            //check for too-long-listing
            final int descriptionFullLength = descriptionText.length();
            final boolean textTooLong = descriptionFullLength > DESCRIPTION_MAX_SAFE_LENGTH;
            if (textTooLong && restrictLength) {
                descriptionText = descriptionText.substring(0, DESCRIPTION_MAX_SAFE_LENGTH);
            }
            final String descriptionTextFinal = descriptionText;
            // translate, if requested
            if (translator == null) {
                AndroidRxUtils.runOnUi(() ->
                    successConsumer.accept(createDescriptionContentHelper(activity, descriptionTextFinal, textTooLong, descriptionFullLength, cache, restrictLength, descriptionView, descriptionStyle))
                );
            } else {
                OfflineTranslateUtils.translateParagraph(translator, status, descriptionTextFinal, translatedText -> successConsumer.accept(createDescriptionContentHelper(activity, translatedText.toString(), textTooLong, descriptionFullLength, cache, restrictLength, descriptionView, descriptionStyle)), errorConsumer);
            }
        }

        @WorkerThread
        private static Pair<CharSequence, Boolean> createDescriptionContentHelper(final Activity activity, final String descriptionText, final boolean textTooLong, final int descriptionFullLength, final Geocache cache, final boolean restrictLength, final TextView descriptionView, final HtmlStyle descriptionStyle) {
            try {
                if (useMarkdown(cache)) {
                    return new Pair<>(descriptionText, textTooLong && restrictLength);
                }
                //Format to HTML. This takes time on long listings or those with e.g. many images...
                final HtmlImage imageGetter = new HtmlImage(cache.getGeocode(), true, false, descriptionView, false);
                final Pair<Spannable, Boolean> renderedHtml = descriptionStyle.render(activity, descriptionText, imageGetter::getDrawable);
                final SpannableStringBuilder description = new SpannableStringBuilder(renderedHtml.first);
                final boolean renderError = renderedHtml.second;

                if (StringUtils.isNotBlank(description)) {
                    handleImageClick(activity, cache, description);
                    WherigoViewUtils.htmlReplaceWherigoClickAction(activity, cache.getGeocode(), description);
                    //display various fixes
                    HtmlUtils.fixRelativeLinks(description, ConnectorFactory.getConnector(cache).getHostUrl() + "/");
                    fixOldGeocheckerLink(activity, cache, description);
                }

                // If description has an HTML construct which may be problematic to render, add a note at the end of the long description.
                // Technically, it may not be a table, but a pre, which has the same problems as a table, so the message is ok even though
                // sometimes technically incorrect.
                if (renderError) {
                    final IConnector connector = ConnectorFactory.getConnector(cache);
                    if (StringUtils.isNotEmpty(cache.getUrl())) {
                        final Spanned tableNote = HtmlCompat.fromHtml(LocalizationUtils.getString(R.string.cache_description_table_note, "<a href=\"" + cache.getUrl() + "\">" + connector.getName() + "</a>"), HtmlCompat.FROM_HTML_MODE_LEGACY);
                        description.append("\n\n").append(TextUtils.setSpan(tableNote, new StyleSpan(Typeface.ITALIC)));
                    }
                }

                //add warning on too-long-listing
                if (textTooLong && restrictLength) {
                    description.append("\n\n")
                            .append(TextParam.id(R.string.cache_description_render_restricted_warning, descriptionFullLength, DESCRIPTION_MAX_SAFE_LENGTH * 100 / descriptionFullLength).getText(null), new StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }

                return new Pair<>(description, textTooLong && restrictLength);
            } catch (final RuntimeException re) {
                Log.e("Problems parsing cache description", re);
                return new Pair<>(LocalizationUtils.getString(R.string.err_load_descr_failed) + ": " + re.getMessage(), false);
            }
        }

        private static void handleImageClick(final Activity activity, final Geocache cache, final Spannable spannable) {
            HtmlUtils.addImageClick(spannable, span -> {
                final String imageUrl = span.getSource();
                final List<Image> listingImages = cache.getNonStaticImages();
                CollectionUtils.filter(listingImages, i -> i.category == Image.ImageCategory.LISTING);

                final int pos = IterableUtils.indexOf(listingImages, i -> ImageUtils.imageUrlForSpoilerCompare(imageUrl).equals(ImageUtils.imageUrlForSpoilerCompare(i.getUrl())));
                ImageViewActivity.openImageView(activity, cache.getGeocode(), listingImages, pos, null);
            });
        }

        /**
         * Old GCParser logic inserted an HTML link to their geochecker (when applicable)
         * directly into the description text.
         * When running on Android 12 this direct URL might be redirected to c:geo under
         * specific system settings, leading to a loop (see #12889), so let's reassign
         * this link to the proper openGeochecker method.
         *
         * @param activity calling activity
         */
        private static void fixOldGeocheckerLink(final Activity activity, final Geocache cache, final Spannable spannable) {
            final String gcLinkInfo = LocalizationUtils.getString(R.string.link_gc_checker);
            HtmlUtils.replaceUrlClickAction(spannable, gcLinkInfo, span -> openGeochecker(activity, cache));
        }
    }

    protected void saveAndNotify() {
        saveAndNotify(CacheDetailActivity.this, cache);
    }

    /** lets the user take a photo or select images to attach to the personal note on the website */
    private void selectPersonalNoteImages(final boolean fromCamera) {
        if (cache == null || personalNoteImageHelper == null) {
            return;
        }
        if (fromCamera) {
            personalNoteImageHelper.getImageFromCamera(cache.getGeocode(), false, null);
        } else {
            personalNoteImageHelper.getMultipleImagesFromStorage(cache.getGeocode(), false, null, null);
        }
    }

    /** scales the given images (like log images) and attaches them to the personal note on the website */
    private void addPersonalNoteImages(@Nullable final List<Uri> imageUris) {
        if (imageUris == null || imageUris.isEmpty()) {
            return;
        }
        final Geocache noteCache = cache;
        if (noteCache == null) {
            // the picker result can arrive before the cache is loaded: upload once it is there
            pendingPersonalNoteImageUris = new ArrayList<>(imageUris);
            return;
        }
        final PersonalNoteCapability connector = ConnectorFactory.getConnectorAs(noteCache, PersonalNoteCapability.class);
        if (connector == null) {
            return;
        }
        // show the images in the strip right away, each with a progress indicator until its upload is done
        final List<NoteImageUpload> uploads = new ArrayList<>();
        for (final Uri imageUri : imageUris) {
            uploads.add(new NoteImageUpload(noteCache.getGeocode(), imageUri));
        }
        personalNoteImageUploads.addAll(uploads);
        refreshPersonalNoteImageStrip();
        // one after the other: each upload first loads the cache page for its verification token
        Schedulers.io().scheduleDirect(() -> {
            for (final NoteImageUpload upload : uploads) {
                final Image image = uploadPersonalNoteImage(connector, noteCache, upload.uri);
                AndroidRxUtils.runOnUi(() -> onPersonalNoteImageUploaded(upload, image));
            }
        });
    }

    /** scales the image like log images and attaches it to the personal note on the website; null on failure */
    @WorkerThread
    @Nullable
    private static Image uploadPersonalNoteImage(@NonNull final PersonalNoteCapability connector, @NonNull final Geocache noteCache, @NonNull final Uri imageUri) {
        // the uploader needs a file; scale/compress into a temporary one like for log images
        final File imageFile = ImageUtils.scaleAndCompressImageToTemporaryFile(imageUri, Settings.getLogImageScale(), 75);
        if (imageFile == null) {
            Log.w("Could not prepare image for personal note upload: " + imageUri);
            return null;
        }
        final Image image = connector.addPersonalNoteImage(noteCache, imageFile);
        if (!imageFile.delete()) {
            Log.i("Temporary image not deleted: " + imageFile);
        }
        return image;
    }

    @MainThread
    private void onPersonalNoteImageUploaded(@NonNull final NoteImageUpload upload, @Nullable final Image image) {
        if (image == null) {
            upload.failed = true; // stays in the strip with an X until tapped
            if (!isFinishing() && !isDestroyed()) {
                refreshPersonalNoteImageStrip();
                showToast(LocalizationUtils.getString(R.string.cache_personal_note_image_add_error));
            }
            return;
        }
        personalNoteImageUploads.remove(upload);
        updatePersonalNoteImages(upload.geocode, images -> images.add(image));
    }

    /** removes a failed upload from the strip */
    private void dismissPersonalNoteImageUpload(@NonNull final NoteImageUpload upload) {
        personalNoteImageUploads.remove(upload);
        refreshPersonalNoteImageStrip();
    }

    /** refreshes only the thumbnails: rebuilding the whole page would be slow and lose the scroll position */
    private void refreshPersonalNoteImageStrip() {
        final TabbedViewPagerFragment<?> page = getPageFragment(Page.DESCRIPTION.id);
        if (page instanceof DescriptionViewCreator) {
            ((DescriptionViewCreator) page).refreshPersonalNoteImages();
        }
    }

    /**
     * Applies a change of the personal note images to the cache currently shown, refreshes the display and saves the cache.
     * Runs on the UI thread: the activity may have loaded a new cache instance meanwhile (e.g. after returning from the image picker).
     */
    @MainThread
    private void updatePersonalNoteImages(@NonNull final String geocode, @NonNull final Consumer<List<Image>> change) {
        if (isFinishing() || isDestroyed()) {
            // this activity was replaced (e.g. on rotation) while the request ran: change the stored cache instead
            // and notify, so the activity showing the cache now reloads it
            final Context appContext = getApplicationContext();
            Schedulers.io().scheduleDirect(() -> {
                final Geocache stored = DataStore.loadCache(geocode, LoadFlags.LOAD_ALL_DB_ONLY);
                if (stored != null) {
                    final List<Image> images = new ArrayList<>(stored.getPersonalNoteImages());
                    change.accept(images);
                    stored.setPersonalNoteImages(images);
                    saveAndNotify(appContext, stored);
                }
            });
            return;
        }
        final Geocache current = cache;
        if (current == null || !geocode.equals(current.getGeocode())) {
            return;
        }
        final List<Image> images = new ArrayList<>(current.getPersonalNoteImages());
        change.accept(images);
        current.setPersonalNoteImages(images);
        refreshPersonalNoteImageStrip();
        // the image gallery holds its own list: let it load again (keeping its state); a load still running is outdated then
        if (imageGallery != null) {
            imageGalleryState = imageGallery.getState();
        }
        imageGallery = null;
        imageGalleryLoading = null;
        final TabbedViewPagerFragment<?> galleryPage = getPageFragment(Page.IMAGEGALLERY.id);
        if (galleryPage != null && galleryPage.getView() != null) {
            galleryPage.notifyDataSetChanged();
        }
        // save without "cache changed" broadcast: it would reload the cache and rebuild all pages, and other views don't show note images
        Schedulers.io().scheduleDirect(() -> DataStore.saveCache(current, EnumSet.of(SaveFlag.DB)));
    }

    /** asks for confirmation, then removes the image from the personal note on the website */
    private void deletePersonalNoteImage(@NonNull final Image image) {
        final Geocache noteCache = cache;
        final PersonalNoteCapability connector = noteCache == null ? null : ConnectorFactory.getConnectorAs(noteCache, PersonalNoteCapability.class);
        final String imageId = image.serviceImageId;
        if (connector == null || StringUtils.isBlank(imageId) || personalNoteImagesDeleting.contains(imageId)) {
            return;
        }
        SimpleDialog.of(this).setTitle(R.string.cache_personal_note_image_delete_title).setMessage(R.string.cache_personal_note_image_delete_message).confirm(() -> {
            // immediate feedback, deleting may take a few seconds
            personalNoteImagesDeleting.add(imageId);
            refreshPersonalNoteImageStrip();
            AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> connector.deletePersonalNoteImage(noteCache, image), deleted -> {
                personalNoteImagesDeleting.remove(imageId);
                if (deleted) {
                    // compare by service image id: the cache shown may be a newer instance than the one the image came from
                    updatePersonalNoteImages(noteCache.getGeocode(), images -> images.removeIf(i -> Objects.equals(i.serviceImageId, imageId)));
                } else if (!isFinishing() && !isDestroyed()) {
                    refreshPersonalNoteImageStrip();
                    showToast(LocalizationUtils.getString(R.string.cache_personal_note_image_delete_error));
                }
            });
        });
    }

    protected void saveAndNotify(final Set<SaveFlag> flags) {
        saveAndNotify(CacheDetailActivity.this, cache, flags);
    }

    protected static void saveAndNotify(final Context context, final Geocache cache) {
        saveAndNotify(context, cache, EnumSet.of(SaveFlag.DB));
    }

    protected static void saveAndNotify(final Context context, final Geocache cache, final Set<SaveFlag> flags) {
        DataStore.saveCache(cache, flags);
        GeocacheChangedBroadcastReceiver.sendBroadcast(context, cache.getGeocode());
    }

    protected void ensureSaved() {
        if (!cache.isOffline()) {
            showToast(LocalizationUtils.getString(R.string.info_cache_saved));
            cache.getLists().add(StoredList.STANDARD_LIST_ID);
            AndroidRxUtils.computationScheduler.scheduleDirect(() -> saveAndNotify(CacheDetailActivity.this, cache, LoadFlags.SAVE_ALL));
            notifyDataSetChanged();
        }
    }

    public static class WaypointsViewCreator extends TabbedViewPagerFragment<CachedetailWaypointsPageBinding> {
        private static final String STATE_WAYPOINT_COORDINATE_FORMAT_POSITIONS = "waypointCoordinateFormatPositions";
        private Geocache cache;
        private final Map<Integer, Integer> waypointCoordinateFormatPositions = new HashMap<>();
        private ClipboardManager.OnPrimaryClipChangedListener clipboardListener;

        @Override
        public void onCreate(final Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            if (savedInstanceState != null) {
                @SuppressWarnings("unchecked")
                final HashMap<Integer, Integer> savedMap = (HashMap<Integer, Integer>) savedInstanceState.getSerializable(STATE_WAYPOINT_COORDINATE_FORMAT_POSITIONS);
                if (savedMap != null) {
                    waypointCoordinateFormatPositions.putAll(savedMap);
                }
            }
        }

        @Override
        public void onSaveInstanceState(@NonNull final Bundle outState) {
            super.onSaveInstanceState(outState);
            outState.putSerializable(STATE_WAYPOINT_COORDINATE_FORMAT_POSITIONS, new HashMap<>(waypointCoordinateFormatPositions));
        }

        private void setClipboardButtonVisibility(final Button createFromClipboard) {
            createFromClipboard.setVisibility(Waypoint.hasClipboardWaypoint() >= 0 ? View.VISIBLE : View.GONE);
        }

        private void addWaypointAndSort(final List<Waypoint> sortedWaypoints, final Waypoint newWaypoint) {
            sortedWaypoints.add(newWaypoint);
            Collections.sort(sortedWaypoints, cache.getWaypointComparator());
        }

        private static List<Waypoint> createWaypointList(final Geocache cache, final boolean sorted) {
            final List<Waypoint> waypointList = new ArrayList<>(sorted ? cache.getSortedWaypointList() : cache.getWaypoints());
            if (!Settings.getHideVisitedWaypoints()) {
                return waypointList;
            }

            final List<Waypoint> filteredWaypointList = new ArrayList<>(waypointList);
            final Iterator<Waypoint> waypointIterator = filteredWaypointList.iterator();
            while (waypointIterator.hasNext()) {
                final Waypoint waypointInIterator = waypointIterator.next();
                if (waypointInIterator.isVisited()) {
                    waypointIterator.remove();
                }
            }
            return filteredWaypointList;
        }

        private static int indexOfWaypoint(final Geocache cache, final Waypoint waypoint) {
            final List<Waypoint> sortedWaypoints = createWaypointList(cache, true);
            return IterableUtils.indexOf(sortedWaypoints, wp -> wp.getId() == waypoint.getId());
        }

        @Override
        public CachedetailWaypointsPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
            return CachedetailWaypointsPageBinding.inflate(inflater, container, false);
        }

        @Override
        public long getPageId() {
            return Page.WAYPOINTS.id;
        }

        @Override
        public void setContent() {
            // retrieve activity and cache - if either if this is null, something is really wrong...
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null) {
                return;
            }
            cache = activity.getCache();
            if (cache == null) {
                return;
            }
            // view not (yet / anymore) available
            if (binding == null) {
                return;
            }

            final LinearLayout rootView = binding.getRoot();
            rootView.setVisibility(View.VISIBLE);
            rootView.setClickable(true);

            // sort waypoints: PP, Sx, FI, OWN
            final List<Waypoint> sortedWaypoints = createWaypointList(cache, true);
            final ArrayAdapter<Waypoint> adapter = new ArrayAdapter<Waypoint>(activity, R.layout.waypoint_item, sortedWaypoints) {
                @NonNull
                @Override
                public View getView(final int position, final View convertView, @NonNull final ViewGroup parent) {
                    View rowView = convertView;
                    if (rowView == null) {
                        rowView = getLayoutInflater().inflate(R.layout.waypoint_item, parent, false);
                        rowView.setClickable(true);
                        rowView.setLongClickable(true);
                        registerForContextMenu(rowView);
                    }
                    WaypointViewHolder holder = (WaypointViewHolder) rowView.getTag();
                    if (holder == null) {
                        holder = new WaypointViewHolder(rowView);
                    }

                    final Waypoint waypoint = getItem(position);
                    fillViewHolder(activity, rowView, holder, waypoint, cache.getVariables());
                    return rowView;
                }
            };

            final ListView v = binding.waypointList;
            v.setAdapter(adapter);
            v.setOnScrollListener(new FastScrollListener(v));

            if (activity.selectedWaypoint != null) {
                final int index = indexOfWaypoint(cache, activity.selectedWaypoint);
                if (index >= 0) {
                    v.setSelection(index);
                }
            }

            //register for changes of variableslist -> calculated waypoints may have changed
            cache.getVariables().addChangeListener(this, s -> activity.runOnUiThread(adapter::notifyDataSetChanged));

            binding.addWaypoint.setOnClickListener(v2 -> {
                    activity.ensureSaved();
                    EditWaypointActivity.startActivityAddWaypoint(activity, cache);
                    if (sortedWaypoints != null && !sortedWaypoints.isEmpty()) {
                        activity.selectedWaypoint = sortedWaypoints.get(sortedWaypoints.size() - 1); // move to bottom where new waypoint will be created
                    }
                    activity.setNeedsRefresh();
                });

            binding.addWaypointCurrentlocation.setOnClickListener(v2 -> {
                activity.ensureSaved();
                final Waypoint newWaypoint = new Waypoint(Waypoint.getDefaultWaypointName(cache, WaypointType.WAYPOINT), WaypointType.WAYPOINT, true);
                final GeoData geoData = LocationDataProvider.getInstance().currentGeo();
                final String currentAccuracy = Units.getDistanceFromMeters(geoData.getAccuracy());
                newWaypoint.setCoords(geoData.getCoords());
                newWaypoint.setGeocode(cache.getGeocode());
                if (cache.addOrChangeWaypoint(newWaypoint, true)) {
                    addWaypointAndSort(sortedWaypoints, newWaypoint);
                    activity.selectedWaypoint = newWaypoint;
                    adapter.notifyDataSetChanged();
                    activity.reinitializePage(Page.WAYPOINTS.id);
                    ActivityMixin.showShortToast(activity, LocalizationUtils.getString(R.string.waypoint_added_current_location, newWaypoint.getName(), currentAccuracy));
                }
            });

            final boolean hasVisitedWaypoints = null != cache.getFirstMatchingWaypoint(Waypoint::isVisited);
            binding.chipVisitedWaypoints.setChecked(!Settings.getHideVisitedWaypoints());
            binding.chipVisitedWaypoints.setVisibility(hasVisitedWaypoints ? View.VISIBLE : View.GONE);
            binding.chipVisitedWaypoints.setOnCheckedChangeListener((buttonView, isChecked) -> {
                Settings.setHideVisitedWaypoints(!isChecked);
                final List<Waypoint> sortedWaypoints2 = createWaypointList(cache, true);
                    adapter.clear();
                    adapter.addAll(sortedWaypoints2);
                    adapter.notifyDataSetChanged();
                    activity.reinitializePage(Page.WAYPOINTS.id);
                });


                // read waypoint from clipboard
            setClipboardButtonVisibility(binding.addWaypointFromclipboard);
            binding.addWaypointFromclipboard.setOnClickListener(v2 -> {
                    final Waypoint oldWaypoint = DataStore.loadWaypoint(Waypoint.hasClipboardWaypoint());
                    if (null != oldWaypoint) {
                        activity.ensureSaved();
                        final Waypoint newWaypoint = cache.duplicateWaypoint(oldWaypoint, cache.getGeocode().equals(oldWaypoint.getGeocode()));
                        if (null != newWaypoint) {
                            CacheDetailActivity.saveAndNotify(getContext(), cache);
                            addWaypointAndSort(sortedWaypoints, newWaypoint);
                            activity.selectedWaypoint = newWaypoint;
                            adapter.notifyDataSetChanged();
                            activity.reinitializePage(Page.WAYPOINTS.id);
                            if (oldWaypoint.isUserDefined()) {
                                SimpleDialog.of((Activity) v.getContext()).setTitle(R.string.cache_waypoints_add_fromclipboard).setMessage(R.string.cache_waypoints_remove_original_waypoint).confirm(() -> {
                                    DataStore.deleteWaypoint(oldWaypoint.getId());
                                    ClipboardUtils.clearClipboard();
                                });
                            }
                        }
                    }
                });

            // setContent() may be called multiple times => replace a previously registered listener instead of adding another one
            ClipboardUtils.removePrimaryClipChangedListener(clipboardListener);
            clipboardListener = () -> {
                if (binding != null) {
                    setClipboardButtonVisibility(binding.addWaypointFromclipboard);
                }
            };
            ClipboardUtils.addPrimaryClipChangedListener(clipboardListener);
        }

        @Override
        public void onDestroyView() {
            ClipboardUtils.removePrimaryClipChangedListener(clipboardListener);
            clipboardListener = null;
            // prevent setContent() from working on (and re-registering listeners for) a destroyed view
            binding = null;
            super.onDestroyView();
        }

        @Override
        public void onDestroy() {
            super.onDestroy();
            if (cache != null && cache.getVariables() != null) {
                cache.getVariables().removeChangeListener(this);
            }
        }

        @SuppressLint("SetTextI18n")
        protected void fillViewHolder(final CacheDetailActivity activity, final View rowView, final WaypointViewHolder holder, final Waypoint wpt, final VariableList varList) {
            // coordinates
            final TextView coordinatesView = holder.binding.coordinates;
            final TextView calculatedCoordinatesView = holder.binding.calculatedCoordinateInfo;
            final Geopoint coordinates = wpt.getCoords();
            final String calcStateJson = wpt.getCalcStateConfig();

            // coordinates
            holder.setCoordinate(coordinates);
            // Set saved coordinate format position for this waypoint
            final int waypointId = wpt.getId();
            final int formatPosition = waypointCoordinateFormatPositions.getOrDefault(waypointId, 0);
            holder.setCoordinateFormatPosition(formatPosition);
            // Listen for format changes and save them
            holder.setOnCoordinateFormatChangedListener(position -> waypointCoordinateFormatPositions.put(waypointId, position));
            CacheDetailsCreator.addShareAction(activity, coordinatesView, s -> GeopointFormatter.reformatForClipboard(s).toString());
            coordinatesView.setVisibility(null != coordinates ? View.VISIBLE : View.GONE);
            calculatedCoordinatesView.setVisibility(null != calcStateJson ? View.VISIBLE : View.GONE);
            final CalculatedCoordinate cc = CalculatedCoordinate.createFromConfig(calcStateJson);
            calculatedCoordinatesView.setText("(x):" + cc.getLatitudePattern() + " | " + cc.getLongitudePattern());
            holder.binding.calculatedCoordinatesIcon.setVisibility(wpt.isCalculated() ? View.VISIBLE : View.GONE);
            if (cc.hasWarning(varList::getValue)) {
                holder.binding.calculatedCoordinatesIcon.setImageTintList(ColorStateList.valueOf(Color.YELLOW));
                holder.binding.calculatedCoordinatesIcon.setImageResource(R.drawable.warning);
            }

            holder.binding.projectionIcon.setVisibility(wpt.hasProjection() ? View.VISIBLE : View.GONE);
            holder.binding.projectionIcon.setImageResource(wpt.getProjectionType().markerId);
            holder.binding.projectionInfo.setVisibility(wpt.hasProjection() ? View.VISIBLE : View.GONE);
            holder.binding.projectionInfo.setText("(↦):" + wpt.getProjectionType().getUserDisplayableInfo(wpt.getProjectionFormula1(), wpt.getProjectionFormula2(), wpt.getProjectionDistanceUnit()));

            // info
            final String waypointInfo = Formatter.formatWaypointInfo(wpt);
            final TextView infoView = holder.binding.info;
            if (StringUtils.isNotBlank(waypointInfo)) {
                infoView.setText(waypointInfo);
                infoView.setVisibility(View.VISIBLE);
            } else {
                infoView.setVisibility(View.GONE);
            }

            // title
            holder.binding.name.setText(StringUtils.isNotBlank(wpt.getName()) ? StringEscapeUtils.unescapeHtml4(wpt.getName()) : coordinates != null ? coordinates.toString() : LocalizationUtils.getString(R.string.waypoint));
            holder.binding.textIcon.setImageDrawable(MapMarkerUtils.getWaypointMarker(activity.getResources(), wpt, false, Settings.getIconScaleEverywhere()).getDrawable());

            // visited
            /* @todo
            if (wpt.isVisited()) {
                final TypedValue typedValue = new TypedValue();
                getTheme().resolveAttribute(R.attr.text_color_grey, typedValue, true);
                if (typedValue.type >= TypedValue.TYPE_FIRST_COLOR_INT && typedValue.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                    // really should be just a color!
                    nameView.setTextColor(typedValue.data);
                }
            }
            */

            // note
            final TextView noteView = holder.binding.note;
            final WaypointNoteTranslation translation = activity.waypointNoteTranslations.get(wpt.getId());
            final boolean isTranslated = translation != null && Strings.CS.equals(translation.originalNote, wpt.getNote());
            if (StringUtils.isNotBlank(wpt.getNote())) {
                noteView.setOnClickListener(new DecryptTextClickListener(noteView));
                noteView.setVisibility(View.VISIBLE);
                final String note = isTranslated ? translation.translatedHtml : wpt.getNote();
                if (isTranslated || TextUtils.containsHtml(note)) {
                    noteView.setText(HtmlCompat.fromHtml(note, HtmlCompat.FROM_HTML_MODE_LEGACY, new HtmlImage(cache.getGeocode(), true, false, noteView, false), new UnknownTagsHandler()), TextView.BufferType.SPANNABLE);
                } else {
                    noteView.setText(note);
                }
            } else {
                noteView.setVisibility(View.GONE);
            }
            holder.binding.noteTranslateHint.setVisibility(isTranslated ? View.VISIBLE : View.GONE);
            if (isTranslated) {
                holder.binding.noteTranslateNote.setText(LocalizationUtils.getString(R.string.translator_translation_success, translation.sourceLanguage));
                holder.binding.noteTranslateButton.setOnClickListener(v -> {
                    activity.selectedWaypoint = wpt;
                    activity.toggleWaypointNoteTranslation(wpt);
                });
            }

            // user note
            final TextView userNoteView = holder.binding.userNote;
            if (StringUtils.isNotBlank(wpt.getUserNote()) && !Strings.CS.equals(wpt.getNote(), wpt.getUserNote())) {
                userNoteView.setOnClickListener(new DecryptTextClickListener(userNoteView));
                userNoteView.setVisibility(View.VISIBLE);
                userNoteView.setText(wpt.getUserNote());
                ViewUtils.setNoteFont(userNoteView, R.dimen.textSize_listsSecondary, R.dimen.textSize_detailsSecondary);
            } else {
                userNoteView.setVisibility(View.GONE);
            }

            final View wpNavView = holder.binding.wpDefaultNavigation;
            wpNavView.setOnClickListener(v -> NavigationAppFactory.startDefaultNavigationApplication(1, activity, wpt));
            wpNavView.setOnLongClickListener(v -> {
                NavigationAppFactory.startDefaultNavigationApplication(2, activity, wpt);
                return true;
            });

            rowView.setOnClickListener(v -> {
                activity.selectedWaypoint = wpt;
                activity.ensureSaved();
                EditWaypointActivity.startActivityEditWaypoint(activity, cache, wpt.getId());
                activity.setNeedsRefresh();
            });

            rowView.setOnLongClickListener(v -> {
                activity.selectedWaypoint = wpt;
                activity.openContextMenu(v);
                return true;
            });
        }
    }

    public static class InventoryViewCreator extends TabbedViewPagerFragment<CachedetailInventoryPageBinding> {

        @Override
        public CachedetailInventoryPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
            return CachedetailInventoryPageBinding.inflate(inflater, container, false);
        }

        @Override
        public long getPageId() {
            return Page.INVENTORY.id;
        }

        @Override
        public void setContent() {
            // retrieve activity and cache - if either if this is null, something is really wrong...
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null) {
                return;
            }
            final Geocache cache = activity.getCache();
            if (cache == null) {
                return;
            }
            binding.getRoot().setVisibility(View.VISIBLE);

            // TODO: fix layout, then switch back to Android-resource and delete copied one
            // this copy is modified to respect the text color
            RecyclerViewProvider.provideRecyclerView(activity, binding.getRoot(), true, true);
            cache.mergeInventory(activity.genericTrackables, activity.processedBrands);
            final TrackableListAdapter adapterTrackables = new TrackableListAdapter(cache.getInventory(), trackable -> TrackableActivity.startActivity(activity, trackable.getGuid(), trackable.getGeocode(), trackable.getName(), cache.getGeocode(), trackable.getBrand().getId()));
            binding.getRoot().setAdapter(adapterTrackables);
            cache.mergeInventory(activity.genericTrackables, activity.processedBrands);
        }
    }

    public static class ImageGalleryCreator extends TabbedViewPagerFragment<CachedetailImagegalleryPageBinding> {

        @Override
        public CachedetailImagegalleryPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
            return CachedetailImagegalleryPageBinding.inflate(inflater, container, false);
        }


        @Override
        public long getPageId() {
            return Page.IMAGEGALLERY.id;
        }

        @Override
        public void setContent() {
            // retrieve activity and cache - if either if this is null, something is really wrong...
            final CacheDetailActivity activity = (CacheDetailActivity) getActivity();
            if (activity == null) {
                return;
            }
            final Geocache cache = activity.getCache();
            if (cache == null) {
                return;
            }
            binding.getRoot().setVisibility(View.VISIBLE);

            final ImageGalleryView imageGallery = binding.getRoot().findViewById(R.id.image_gallery);
            if (activity.imageGallery == null && activity.imageGalleryLoading != imageGallery) {
                // collecting images requires storage access (e.g. local spoiler folder), which may block for several seconds
                // => do it in background and initialize gallery afterwards on UI thread
                activity.imageGalleryLoading = imageGallery;
                final String geocode = cache.getGeocode();
                AndroidRxUtils.andThenOnUi(Schedulers.io(),
                        () -> new Pair<>(cache.getNonStaticImages(), geocode == null ? null : new ImageUtils.ImageFolderCategoryHandler(geocode).preloadImages()),
                        images -> {
                            if (activity.imageGalleryLoading != imageGallery || activity.isFinishing() || activity.isDestroyed()) {
                                return; // outdated result (e.g. cache was reloaded in the meantime) or activity gone
                            }
                            activity.imageGalleryLoading = null;
                            initializeImageGallery(activity, imageGallery, geocode, images.first, images.second);
                        });
            }
        }

        private void initializeImageGallery(final CacheDetailActivity activity, final ImageGalleryView imageGallery, final String geocode,
                                            final List<Image> images, @Nullable final ImageUtils.ImageFolderCategoryHandler ownCategoryHandler) {
            ImageUtils.initializeImageGallery(imageGallery, geocode, images, ownCategoryHandler);
            // Make sure the cache is in the local DB before the user adds images to its image folder.
            imageGallery.setBeforeImageAddAction(activity::ensureSaved);
            activity.imageGallery = imageGallery;
            imageGallery.initializeToPosition(activity.imageGalleryPos);
            reinitializeTitle();
            imageGallery.setImageCountChangeCallback((ig, c) -> reinitializeTitle());
            if (activity.imageGalleryState != null) {
                imageGallery.setState(activity.imageGalleryState);
            }
            if (activity.imageGalleryResultRequestCode >= 0) {
                imageGallery.onActivityResult(activity.imageGalleryResultRequestCode, activity.imageGalleryResultResultCode, activity.imageGalleryData);
            }
            activity.imageGalleryState = null;
            activity.imageGalleryResultRequestCode = -1;
            activity.imageGalleryResultResultCode = 0;
            activity.imageGalleryData = null;
        }
    }

    public static void startActivity(final Context context, final String geocode, final String cacheName) {
        final Intent cachesIntent = new Intent(context, CacheDetailActivity.class);
        cachesIntent.putExtra(Intents.EXTRA_GEOCODE, geocode);
        cachesIntent.putExtra(Intents.EXTRA_NAME, cacheName);
        context.startActivity(cachesIntent);
    }

    @Override
    protected void onActivityResult(final int requestCode, final int resultCode, @Nullable final Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (personalNoteImageHelper != null && personalNoteImageHelper.onActivityResult(requestCode, resultCode, data)) {
            return;
        }
        final Image noteImageToDelete = ImageViewActivity.getImageToDelete(requestCode, resultCode, data);
        if (noteImageToDelete != null) {
            // only the personal note strip opens the viewer with a delete action
            deletePersonalNoteImage(noteImageToDelete);
            return;
        }
        if (imageGallery != null) {
            imageGallery.onActivityResult(requestCode, resultCode, data);
        } else {
            imageGalleryResultRequestCode = requestCode;
            imageGalleryResultResultCode = resultCode;
            imageGalleryData = data;
        }
        if (requestCode == REQUEST_CODE_LOG && resultCode == Activity.RESULT_OK && data != null) {
            ShareUtils.showLogPostedSnackbar(this, data, findViewById(R.id.tab_layout));
        }
    }

    @Override
    public void onActivityReenter(final int resultCode, final Intent data) {
        super.onActivityReenter(resultCode, data);
        this.imageGalleryPos = ImageGalleryView.onActivityReenter(this, this.imageGallery, data);
    }

    public static void startActivityGuid(final Context context, final String guid, final String cacheName) {
        final Intent cacheIntent = new Intent(context, CacheDetailActivity.class);
        cacheIntent.putExtra(Intents.EXTRA_GUID, guid);
        cacheIntent.putExtra(Intents.EXTRA_NAME, cacheName);
        context.startActivity(cacheIntent);
    }

    /**
     * A dialog to allow the user to select reseting coordinates local/remote/both.
     */
    private AlertDialog createResetCacheCoordinatesDialog(final Waypoint wpt) {

        final AlertDialog.Builder builder = Dialogs.newBuilder(this);
        builder.setTitle(R.string.waypoint_reset_cache_coords);

        final String[] items = {LocalizationUtils.getString(R.string.waypoint_localy_reset_cache_coords), LocalizationUtils.getString(R.string.waypoint_reset_local_and_remote_cache_coords)};
        builder.setSingleChoiceItems(items, 0, (dialog, which) -> {
            dialog.dismiss();
            final HandlerResetCoordinates handler = new HandlerResetCoordinates(CacheDetailActivity.this, which == 1);
            handler.showProgress();
            resetCoords(cache, handler, wpt, which == 0 || which == 1, which == 1);
        });
        return builder.create();
    }

    private static class HandlerResetCoordinates extends ProgressBarDisposableHandler {
        public static final int LOCAL = 0;
        public static final int ON_WEBSITE = 1;
        private boolean remoteFinished = false;
        private boolean localFinished = false;
        private final boolean resetRemote;

        protected HandlerResetCoordinates(final CacheDetailActivity activity, final boolean resetRemote) {
            super(activity);
            this.resetRemote = resetRemote;
        }

        @Override
        public void handleRegularMessage(final Message msg) {
            if (msg.what == LOCAL) {
                localFinished = true;
            } else {
                remoteFinished = true;
            }

            if (localFinished && (remoteFinished || !resetRemote)) {
                final CacheDetailActivity cacheDetailActivity = (CacheDetailActivity) activityRef.get();
                if (cacheDetailActivity != null) {
                    cacheDetailActivity.notifyDataSetChanged();
                }
                dismissProgress();
            }
        }
    }

    private void resetCoords(final Geocache cache, final Handler handler, final Waypoint wpt, final boolean local, final boolean remote) {
        AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
            if (local) {
                cache.resetUserModifiedCoords(wpt);
                handler.sendEmptyMessage(HandlerResetCoordinates.LOCAL);
            }

            final IConnector con = ConnectorFactory.getConnector(cache);
            if (remote && con.supportsOwnCoordinates()) {
                final boolean result = con.deleteModifiedCoordinates(cache);

                runOnUiThread(() -> {
                    if (result) {
                        showToast(LocalizationUtils.getString(R.string.waypoint_coordinates_has_been_reset_on_website));
                    } else {
                        showToast(LocalizationUtils.getString(R.string.waypoint_coordinates_upload_error));
                    }
                    handler.sendEmptyMessage(HandlerResetCoordinates.ON_WEBSITE);
                    notifyDataSetChanged();
                });

            }
        });
    }

    @Override
    protected String getTitle(final long pageId) {
        // show number of waypoints directly in waypoint title
        if (pageId == Page.WAYPOINTS.id) {
            final int waypointCount = cache == null ? 0 : cache.getWaypoints().size();
            return LocalizationUtils.getString(R.string.waypoints_tabtitle, waypointCount);
        } else if (pageId == Page.VARIABLES.id) {
            final int varCount = cache == null ? 0 : cache.getVariables().size();
            return LocalizationUtils.getString(Page.VARIABLES.titleStringId) + " (" + varCount + ")";
        } else if (pageId == Page.IMAGEGALLERY.id) {
            String title = LocalizationUtils.getString(Page.IMAGEGALLERY.titleStringId);
            if (this.imageGallery != null) {
                title += " (" + this.imageGallery.getImageCount() + ")";
            }
            return  title;
        } else if (pageId == Page.LOGSFRIENDS.id) {
            final int logCount = cache == null ? 0 : CacheLogsViewCreator.getLogCountOfSeparateTab(cache);
            return LocalizationUtils.getString(Page.LOGSFRIENDS.titleStringId) + " (" + logCount + ")";
        }
        return LocalizationUtils.getString(Page.find(pageId).titleStringId);
    }

    @NonNull
    public static String getListingForTranslate(final Geocache cache) {
        if (cache == null) {
            return "";
        }
        return TranslationUtils.prepareForTranslation(getDescriptionText(cache), cache.getHint());
    }

    @NonNull
    public static String getDescriptionText(final Geocache cache) {
        if (cache == null) {
            return "";
        }
        //combine short and long description to the final description to render
        String descriptionText = cache.getDescription();
        final String shortDescriptionText = cache.getShortDescription();
        if (StringUtils.isNotBlank(shortDescriptionText)) {
            final int index = Strings.CS.indexOf(descriptionText, shortDescriptionText);
            // allow up to 200 characters of HTML formatting
            if (index < 0 || index > 200) {
                descriptionText = shortDescriptionText + "\n" + descriptionText;
            }
        }
        return descriptionText;
    }

    protected long[] getOrderedPages() {
        final ArrayList<Long> pages = new ArrayList<>();
        pages.add(Page.VARIABLES.id);
        pages.add(Page.WAYPOINTS.id);
        pages.add(Page.DETAILS.id);
        pages.add(Page.DESCRIPTION.id);
        // enforce showing the empty log book if new entries can be added
        if (cache != null) {
            if (cache.supportsLogging() || !cache.getLogs().isEmpty()) {
                pages.add(Page.LOGS.id);
            }
            if (friendLogsSeparateTab && CacheLogsViewCreator.hasLogsForSeparateTab(cache)) {
                pages.add(Page.LOGSFRIENDS.id);
            }
            if (CollectionUtils.isNotEmpty(cache.getInventory()) || CollectionUtils.isNotEmpty(genericTrackables)) {
                pages.add(Page.INVENTORY.id);
            }
            pages.add(Page.IMAGEGALLERY.id);
        }

        final long[] result = new long[pages.size()];
        for (int i = 0; i < pages.size(); i++) {
            result[i] = pages.get(i);
        }
        return result;
    }

    @Override
    @SuppressWarnings("rawtypes")
    protected TabbedViewPagerFragment createNewFragment(final long pageId) {
        if (pageId == Page.DETAILS.id) {
            return new DetailsViewCreator();
        } else if (pageId == Page.DESCRIPTION.id) {
            return new DescriptionViewCreator();
        } else if (pageId == Page.LOGS.id) {
            return CacheLogsViewCreator.newInstance(friendLogsSeparateTab ? CacheLogsViewCreator.Mode.ALL_PLAIN : CacheLogsViewCreator.Mode.INTEGRATED);
        } else if (pageId == Page.LOGSFRIENDS.id) {
            return CacheLogsViewCreator.newInstance(CacheLogsViewCreator.Mode.SPECIAL_ONLY);
        } else if (pageId == Page.WAYPOINTS.id) {
            return new WaypointsViewCreator();
        } else if (pageId == Page.INVENTORY.id) {
            return new InventoryViewCreator();
        } else if (pageId == Page.IMAGEGALLERY.id) {
            return new ImageGalleryCreator();
        } else if (pageId == Page.VARIABLES.id) {
            return new VariablesViewPageFragment();
        }
        throw new IllegalStateException(); // cannot happen as long as switch case is enum complete
    }

    public Geocache getCache() {
        return cache;
    }

    private static class StoreCacheHandler extends ProgressButtonDisposableHandler {

        StoreCacheHandler(final CacheDetailActivity activity) {
            super(activity);
        }

        @Override
        public void handleRegularMessage(final Message msg) {
            if (msg.what != UPDATE_LOAD_PROGRESS_DETAIL) {
                super.handleRegularMessage(msg);
                notifyDataSetChanged(activityRef);
            }
        }
    }

    private static final class RefreshCacheHandler extends ProgressBarDisposableHandler {

        RefreshCacheHandler(final CacheDetailActivity activity) {
            super(activity);
        }

        @Override
        public void handleRegularMessage(final Message msg) {
            final CacheDetailActivity cacheDetailActivity = (CacheDetailActivity) activityRef.get();
            if (msg.what == UPDATE_SHOW_STATUS_TOAST && msg.obj instanceof String) {
                showToast((String) msg.obj);
            } else if (msg.what != UPDATE_LOAD_PROGRESS_DETAIL) {
                if (cacheDetailActivity != null) {
                    dismissProgress(LocalizationUtils.getString(R.string.cachedetails_progress_refresh, cacheDetailActivity.geocode));
                    cacheDetailActivity.translationStatus.setNotTranslated();
                    cacheDetailActivity.waypointNoteTranslations.clear();
                }
                notifyDataSetChanged(activityRef);
            }
        }
    }

    private static final class ChangeNotificationHandler extends ProgressBarDisposableHandler {

        ChangeNotificationHandler(final CacheDetailActivity activity) {
            super(activity);
        }

        @Override
        public void handleMessage(final Message msg) {
            notifyDataSetChanged(activityRef);
            dismissProgress();
        }
    }

    private static void notifyDataSetChanged(final WeakReference<AbstractActivity> activityRef) {
        final CacheDetailActivity activity = (CacheDetailActivity) activityRef.get();
        if (activity != null) {
            activity.notifyDataSetChanged();
        }
    }

    protected void storeCache(final Set<Integer> listIds) {
        final StoreCacheHandler storeCacheHandler = new StoreCacheHandler(CacheDetailActivity.this);
        storeCacheHandler.showProgress(findViewById(R.id.offline_store));
        AndroidRxUtils.networkScheduler.scheduleDirect(() -> cache.store(listIds, storeCacheHandler));
    }

    public static void editPersonalNote(final Geocache cache, final CacheDetailActivity activity) {
        if (cache == null) {
            return;
        }
        if (cache.getVariables().wasModified()) {
            // make sure variables state gets updated before saving cache
            cache.getVariables().saveState();
        }
        activity.ensureSaved();
        final FragmentManager fm = ActivityMixin.getUsableFragmentManager(activity);
        if (fm == null) {
            return;
        }
        final PersonalNoteCapability connector = ConnectorFactory.getConnectorAs(cache, PersonalNoteCapability.class);
        final EditNoteDialog dialog = EditNoteDialog.newInstance(cache.getPersonalNote(), cache.isPreventWaypointsFromNote(), (connector != null && connector.canAddPersonalNote(cache)));
        dialog.show(fm, "fragment_edit_note");
    }

    @Override
    public void onFinishEditNoteDialog(final String note, final boolean preventWaypointsFromNote, final boolean uploadNote) {
        setNewPersonalNote(note, preventWaypointsFromNote);
        if (uploadNote) {
            checkAndUploadPersonalNote(ConnectorFactory.getConnectorAs(cache, PersonalNoteCapability.class));
        }
        scrollToBottom();
        lastActionWasEditNote = true;
    }

    @Override
    public void onDismissEditNoteDialog() {
        if (activityIsStartedForEditNote) {
            finish();
        }
    }

    private void uploadPersonalNote() {
        final ProgressButtonDisposableHandler myHandler = new ProgressButtonDisposableHandler(this);
        myHandler.showProgress(findViewById(R.id.upload_personalnote));

        myHandler.add(AndroidRxUtils.networkScheduler.scheduleDirect(() -> {
            final PersonalNoteCapability connector = (PersonalNoteCapability) ConnectorFactory.getConnector(cache);
            final boolean success = connector.uploadPersonalNote(cache);
            final Message msg = Message.obtain();
            final Bundle bundle = new Bundle();
            bundle.putString(SimpleDisposableHandler.MESSAGE_TEXT,
                    LocalizationUtils.getString(success ? R.string.cache_personal_note_upload_done : R.string.cache_personal_note_upload_error));
            msg.setData(bundle);
            myHandler.sendMessage(msg);
        }));
    }

    private void checkAndUploadPersonalNote(final PersonalNoteCapability connector) {
        final int personalNoteLength = StringUtils.length(cache.getPersonalNote());
        if (personalNoteLength > connector.getPersonalNoteMaxChars()) {
            final int reduceLength = personalNoteLength - connector.getPersonalNoteMaxChars();
            SimpleDialog.of(this).setTitle(R.string.cache_personal_note_limit).setMessage(R.string.cache_personal_note_truncated_by, reduceLength, connector.getPersonalNoteMaxChars(), connector.getName()).confirm(
                    this::uploadPersonalNote);
        } else {
            uploadPersonalNote();
        }
    }

    public void removeWaypointsFromPersonalNote(final Geocache cache) {
        ensureSaved();

        final String note = cache.getPersonalNote() == null ? "" : cache.getPersonalNote();
        final String newNote = CacheArtefactParser.removeParseableWaypointsFromText(note);
        if (newNote != null) {
            setNewPersonalNote(newNote);
        }
        showShortToast(note.equals(newNote) ? R.string.cache_personal_note_removewaypoints_nowaypoints : R.string.cache_personal_note_removedwaypoints);
    }

    public void storeWaypointsInPersonalNote(final Geocache cache) {
        ensureSaved();

        final String note = cache.getPersonalNote() == null ? "" : cache.getPersonalNote();

        //only user modified waypoints
        final List<Waypoint> userModifiedWaypoints = new ArrayList<>();
        for (Waypoint w : cache.getWaypoints()) {
            if (w.isUserModified()) {
                userModifiedWaypoints.add(w);
            }
        }
        if (userModifiedWaypoints.isEmpty() && cache.getVariables().isEmpty()) {
            showShortToast(LocalizationUtils.getString(R.string.cache_personal_note_storewaypoints_nowaypoints));
            return;
        }

        final String newNote = CacheArtefactParser.putParseableWaypointsInText(note, userModifiedWaypoints, cache.getVariables());
        setNewPersonalNote(newNote);
        showShortToast(R.string.cache_personal_note_storewaypoints_success);
    }

    private void setNewPersonalNote(final String newNote) {
        setNewPersonalNote(newNote, cache.isPreventWaypointsFromNote());
    }

    /**
     * Internal method to set new personal note and update all corresponding entities (DB, dialogs etc)
     *
     * @param newNote                     new note to set
     * @param newPreventWaypointsFromNote new preventWaypointsFromNote flag to set
     */
    private void setNewPersonalNote(final String newNote, final boolean newPreventWaypointsFromNote) {
        // trim note to avoid unnecessary uploads for whitespace only changes
        final String trimmedNote = StringUtils.trim(newNote);

        final String oldAllUserNotes = cache.getAllUserNotes();

        cache.setPersonalNote(trimmedNote);
        cache.setPreventWaypointsFromNote(newPreventWaypointsFromNote);

        if (cache.addCacheArtefactsFromNotes(oldAllUserNotes)) {
            reinitializePage(Page.WAYPOINTS.id);
            /* @todo mb Does above line work?
            final PageViewCreator wpViewCreator = getViewCreator(Page.WAYPOINTS);
            if (wpViewCreator != null) {
                wpViewCreator.notifyDataSetChanged();
            }
            */
        }
        setMenuPreventWaypointsFromNote(cache.isPreventWaypointsFromNote());

        final TextView personalNoteView = findViewById(R.id.personalnote);
        final View separator = findViewById(R.id.personalnote_button_separator);
        if (personalNoteView != null) {
            setPersonalNote(personalNoteView, separator, trimmedNote, !cache.getPersonalNoteImages().isEmpty());
        } else {
            reinitializePage(Page.DESCRIPTION.id);
        }
        adjustPersonalNoteVarsOutOfSyncButton();

        Schedulers.io().scheduleDirect(this::saveAndNotify);
    }

    private void adjustPersonalNoteVarsOutOfSyncButton() {
        adjustPersonalNoteVarsOutOfSyncButton(findViewById(R.id.personalnote_vars_out_of_sync));
    }

    private void adjustPersonalNoteVarsOutOfSyncButton(@Nullable final TextView personalNotOutOfSync) {
        if (personalNotOutOfSync == null) {
            return;
        }
        final Map<String, Pair<String, String>> varsOutOfSync = cache.getVariableDifferencesFromUserNotes();
        personalNotOutOfSync.setVisibility(varsOutOfSync.isEmpty() ? View.GONE : View.VISIBLE);
        personalNotOutOfSync.setText(LocalizationUtils.getString(R.string.cache_personal_note_vars_out_of_sync, varsOutOfSync.size()));
    }

    private static void setPersonalNote(final TextView personalNoteView, final View separator, final String personalNote, final boolean hasPersonalNoteImages) {
        personalNoteView.setText(personalNote, TextView.BufferType.SPANNABLE);
        ViewUtils.setNoteFont(personalNoteView, R.dimen.textSize_detailsPrimary, R.dimen.textSize_detailsSecondary);
        if (StringUtils.isNotBlank(personalNote)) {
            personalNoteView.setVisibility(View.VISIBLE);
            ViewUtils.safeAddLinks(personalNoteView, Linkify.MAP_ADDRESSES | Linkify.WEB_URLS);
            ViewUtils.fixWebLinkEnds(personalNoteView);
        } else {
            personalNoteView.setVisibility(View.GONE);
        }
        separator.setVisibility(StringUtils.isNotBlank(personalNote) || hasPersonalNoteImages ? View.VISIBLE : View.GONE);
    }

    @Override
    public void navigateTo() {
        startDefaultNavigation();
    }

    @Override
    public void showNavigationMenu() {
        NavigationAppFactory.showNavigationMenu(this, cache, null, null);
    }

    @Override
    public void cachesAround() {
        CacheListActivity.startActivityCoordinates(this, cache.getCoords(), cache.getName());
    }

    public void setNeedsRefresh() {
        refreshOnResume = true;
    }
}
