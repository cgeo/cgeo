package cgeo.geocaching.unifiedmap;

import cgeo.geocaching.AboutActivity;
import cgeo.geocaching.AbstractDialogFragment;
import cgeo.geocaching.CacheListActivity;
import cgeo.geocaching.Intents;
import cgeo.geocaching.R;
import cgeo.geocaching.SearchResult;
import cgeo.geocaching.activity.AbstractNavigationBarMapActivity;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.activity.FilteredActivity;
import cgeo.geocaching.downloader.DownloaderUtils;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.export.IndividualRouteExportTask;
import cgeo.geocaching.export.TrailHistoryExportTask;
import cgeo.geocaching.filters.FilterUtils;
import cgeo.geocaching.filters.NamedFilter;
import cgeo.geocaching.filters.core.GeocacheFilter;
import cgeo.geocaching.filters.core.GeocacheFilterContext;
import cgeo.geocaching.filters.gui.GeocacheFilterActivity;
import cgeo.geocaching.list.AbstractList;
import cgeo.geocaching.list.PseudoList;
import cgeo.geocaching.list.StoredListUserInterface;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.Viewport;
import cgeo.geocaching.location.WaypointDistanceInfo;
import cgeo.geocaching.log.LoggingUI;
import cgeo.geocaching.maps.MapSettingsUtils;
import cgeo.geocaching.maps.MapStarUtils;
import cgeo.geocaching.maps.MapUtils;
import cgeo.geocaching.maps.PositionHistory;
import cgeo.geocaching.maps.RouteTrackUtils;
import cgeo.geocaching.maps.routing.Routing;
import cgeo.geocaching.maps.routing.RoutingMode;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.models.INamedGeoCoordinate;
import cgeo.geocaching.models.MapSelectableItem;
import cgeo.geocaching.models.Route;
import cgeo.geocaching.models.RouteItem;
import cgeo.geocaching.models.Waypoint;
import cgeo.geocaching.sensors.GeoDirHandler;
import cgeo.geocaching.sensors.LocationDataProvider;
import cgeo.geocaching.service.CacheDownloaderService;
import cgeo.geocaching.service.GeocacheChangedBroadcastReceiver;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.sorting.TargetDistanceComparator;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.CacheListActionBarChooser;
import cgeo.geocaching.ui.GeoItemSelectorUtils;
import cgeo.geocaching.ui.RepeatOnHoldListener;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.ToggleItemType;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.ui.dialog.SimplePopupMenu;
import cgeo.geocaching.unifiedmap.geoitemlayer.GeoItemLayer;
import cgeo.geocaching.unifiedmap.geoitemlayer.GeoItemTestLayer;
import cgeo.geocaching.unifiedmap.layers.CacheCirclesLayer;
import cgeo.geocaching.unifiedmap.layers.CoordsIndicatorLayer;
import cgeo.geocaching.unifiedmap.layers.ElevationChart;
import cgeo.geocaching.unifiedmap.layers.GeoItemsLayer;
import cgeo.geocaching.unifiedmap.layers.GeofenceCirclesLayer;
import cgeo.geocaching.unifiedmap.layers.IndividualRouteLayer;
import cgeo.geocaching.unifiedmap.layers.NavigationTargetLayer;
import cgeo.geocaching.unifiedmap.layers.PositionHistoryLayer;
import cgeo.geocaching.unifiedmap.layers.PositionLayer;
import cgeo.geocaching.unifiedmap.layers.TracksLayer;
import cgeo.geocaching.unifiedmap.layers.WherigoLayer;
import cgeo.geocaching.unifiedmap.overlays.TileOverlayMenuHelper;
import cgeo.geocaching.unifiedmap.overlays.TileOverlays;
import cgeo.geocaching.unifiedmap.tileproviders.AbstractTileProvider;
import cgeo.geocaching.unifiedmap.tileproviders.TileProviderFactory;
import cgeo.geocaching.utils.ActionBarUtils;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.CacheUtils;
import cgeo.geocaching.utils.CommonUtils;
import cgeo.geocaching.utils.CompactIconModeUtils;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.HistoryTrackUtils;
import cgeo.geocaching.utils.LifecycleAwareBroadcastReceiver;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.MapMarkerUtils;
import cgeo.geocaching.utils.MenuUtils;
import cgeo.geocaching.utils.ShareUtils;
import cgeo.geocaching.utils.TextUtils;
import cgeo.geocaching.utils.functions.Func1;
import cgeo.geocaching.wherigo.WherigoGame;
import cgeo.geocaching.wherigo.WherigoThingType;
import cgeo.geocaching.wherigo.WherigoViewUtils;
import cgeo.geocaching.wherigo.openwig.Zone;
import static cgeo.geocaching.filters.gui.GeocacheFilterActivity.EXTRA_FILTER_CONTEXT;
import static cgeo.geocaching.settings.Settings.MAPROTATION_AUTO_LOWPOWER;
import static cgeo.geocaching.settings.Settings.MAPROTATION_AUTO_PRECISE;
import static cgeo.geocaching.settings.Settings.MAPROTATION_MANUAL;
import static cgeo.geocaching.settings.Settings.MAPROTATION_OFF;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.BUNDLE_MAPTYPE;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_List;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_PlainMap;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_SelectCoords;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_TargetCoords;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_TargetGeocode;
import static cgeo.geocaching.unifiedmap.UnifiedMapType.UnifiedMapTypeType.UMTT_Viewport;
import static cgeo.geocaching.unifiedmap.tileproviders.TileProviderFactory.MAP_LANGUAGE_DEFAULT_ID;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Point;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.util.Pair;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import static android.view.View.GONE;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.lifecycle.ViewModelProvider;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import static java.lang.Boolean.TRUE;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.apache.commons.collections4.IterableUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

public class UnifiedMapActivity extends AbstractNavigationBarMapActivity implements FilteredActivity, AbstractDialogFragment.TargetUpdateReceiver {

    // Activity should only contain display logic, everything else goes into the ViewModel

    private static final String LOGPRAEFIX = "UnifiedMapActivity:";

    private static final String STATE_ROUTETRACKUTILS = "routetrackutils";
    private static final String ROUTING_SERVICE_KEY = "UnifiedMap";
    private static final int REQUEST_CODE_LOG = 1001;

    private UnifiedMapViewModel viewModel = null;
    private AbstractTileProvider tileProvider = null;
    private AbstractMapFragment mapFragment = null;
    private final List<GeoItemLayer<?>> layers = new ArrayList<>();
    GeoItemLayer<String> clickableItemsLayer;
    GeoItemLayer<String> nonClickableItemsLayer;
    NavigationTargetLayer navigationTargetLayer = null;
    boolean forceCompactIcons = false;

    private LocUpdater geoDirUpdate;
    private final CompositeDisposable resumeDisposables = new CompositeDisposable();
    private final int[] inFollowMyLocation = { 0 };

    private RouteTrackUtils routeTrackUtils = null;
    private ElevationChart elevationChartUtils = null;
    private String lastElevationChartRoute = null; // null=none, empty=individual route, other=track
    private Dialog mapSettingsPopup = null;

    //private boolean overridePositionAndZoom = false; // to preserve those on config changes in favour to mapType defaults
    private enum CacheReloadState { REFRESH, INITIALIZE, RESUME }
    private CacheReloadState cacheReloadState = CacheReloadState.REFRESH;

    private int wherigoListenerId;
    private Menu toolbarMenu;

    private final CacheListActionBarChooser listChooser = new CacheListActionBarChooser(this, this::getSupportActionBar, newListId -> {
        final Optional<AbstractList> lNew = StoredListUserInterface.getMenuLists(false, PseudoList.NEW_LIST.id).stream().filter(l2 -> l2.id == newListId).findFirst();
        if (lNew.isPresent()) {
            new UnifiedMapType(newListId).launchMap(this);
            finish();
        }
    });

    private static WeakReference<UnifiedMapActivity> unifiedMapActivity = new WeakReference<>(null);

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        acquireUnifiedMap(this);

        setContentView(R.layout.unifiedmap_activity);
        showSpacer(true);
        if (null != findViewById(R.id.live_map_status)) {
            findViewById(R.id.live_map_status).getBackground().mutate();
        }

        viewModel = new ViewModelProvider(this).get(UnifiedMapViewModel.class);
        TrailHistoryExportTask.attach(this, this::clearTrailHistory);
        IndividualRouteExportTask.attach(this);

        // get data from intent
        final Bundle extras = getIntent().getExtras();
        final UnifiedMapType extraMapType = extras == null ? null : extras.getParcelable(BUNDLE_MAPTYPE);
        if (extraMapType != null) {
            viewModel.mapType = extraMapType;
        }

        // set cache reload state according to whether this is a first map initialization or a resume
        this.cacheReloadState = savedInstanceState == null ? CacheReloadState.INITIALIZE : CacheReloadState.RESUME;

        viewModel.followMyLocation.setValue(viewModel.mapType.followMyLocation);

        viewModel.transientIsLiveEnabled.observe(this, live -> viewModel.liveMapHandler.setLiveEnabled(live));

        viewModel.transientIsLiveEnabled.setValue(viewModel.mapType.enableLiveMap() && Settings.isLiveMap());

        routeTrackUtils = new RouteTrackUtils(this, savedInstanceState == null ? null : savedInstanceState.getBundle(STATE_ROUTETRACKUTILS), this::centerMap, viewModel::clearIndividualRoute, viewModel::reloadIndividualRoute, viewModel::setTrack, this::isTargetSet);
        viewModel.configureProximityNotification();
        if (viewModel.proximityNotification.getValue() != null) {
            viewModel.proximityNotification.getValue().setTextNotifications(this);
        }

        viewModel.viewportIdle.observe(this, viewport -> viewModel.liveMapHandler.setViewport(viewport));
        viewModel.liveLoadStatus.observe(this, this::setLiveLoadStatus);

        viewModel.trackUpdater.observe(this, event -> routeTrackUtils.updateRouteTrackButtonVisibility(findViewById(R.id.container_individualroute), viewModel.individualRoute.getValue()));
        viewModel.individualRoute.observe(this, individualRoute -> routeTrackUtils.updateRouteTrackButtonVisibility(findViewById(R.id.container_individualroute), individualRoute));
        viewModel.followMyLocation.observe(this, this::initFollowMyLocation);
        viewModel.location.observe(this, this::handleLocUpdate);

        // wherigo
        final View view = findViewById(R.id.map_wherigo_popup);
        if (view != null) {
            view.setOnClickListener(v -> openWherigoPopup());
        }

        geoDirUpdate = new LocUpdater(this);

        // initialize layers
        layers.clear();

        clickableItemsLayer = new GeoItemLayer<>("clickableItems");
        nonClickableItemsLayer = new GeoItemLayer<>("nonClickableItems"); // default layer for all map items not worth an own layer

        layers.add(clickableItemsLayer);
        layers.add(nonClickableItemsLayer);

        new GeoItemTestLayer().initforUnifiedMap(clickableItemsLayer);

        new PositionLayer(this, nonClickableItemsLayer);
        new CoordsIndicatorLayer(this, nonClickableItemsLayer);
        new PositionHistoryLayer(this, nonClickableItemsLayer);
        new TracksLayer(this, clickableItemsLayer);
        navigationTargetLayer = new NavigationTargetLayer(this, clickableItemsLayer);
        new CacheCirclesLayer(this, nonClickableItemsLayer);
        new GeofenceCirclesLayer(this, nonClickableItemsLayer);

        new IndividualRouteLayer(this, clickableItemsLayer);
        new GeoItemsLayer(this, clickableItemsLayer);

        viewModel.init(routeTrackUtils);

        changeMapSource(Settings.getTileProvider());

        FilterUtils.initializeFilterBar(findViewById(R.id.filter_bar), this);
        MapUtils.updateFilterBar(this, viewModel.mapType.filterContext);

        Routing.connect(ROUTING_SERVICE_KEY, () -> viewModel.reloadIndividualRoute(), this);
        viewModel.reloadIndividualRoute();

        CompactIconModeUtils.setCompactIconModeThreshold(getResources());

        viewModel.caches.observeForNotification(this, () -> {
            refreshListChooser();
            refreshWaypoints(viewModel);
        });
        viewModel.viewportIdle.observe(this, vp -> {
            refreshListChooser();
            refreshWaypoints(viewModel);
            refreshLiveStatusView();
        });
        viewModel.zoomLevel.observe(this, zoomLevel -> refreshListChooser());


        MapUtils.showMapOneTimeMessages(this, viewModel.mapType.type);

        getLifecycle().addObserver(new GeocacheChangedBroadcastReceiver(this, true) {
            @Override
            protected void onReceive(final Context context, final String geocode) {
                if (GeocacheChangedBroadcastReceiver.NAMED_FILTER_CHANGED.equals(geocode)) {
                    reloadCachesAndWaypoints();
                    invalidateOptionsMenu();
                    ToggleItemType.NAMED_FILTERS.toggleMenuItem(toolbarMenu.findItem(R.id.menu_marker), Settings.isConditionalCacheMarkersEnabled());
                    return;
                }
                handleGeocodeChangedBroadcastReceived(geocode);
            }
        });

        getLifecycle().addObserver(new LifecycleAwareBroadcastReceiver(this, Intents.ACTION_INDIVIDUALROUTE_CHANGED) {
            @Override
            public void onReceive(final Context context, final Intent intent) {
                viewModel.reloadIndividualRoute();
            }
        });

        getLifecycle().addObserver(new LifecycleAwareBroadcastReceiver(this, Intents.ACTION_ELEVATIONCHART_CLOSED) {
            @Override
            public void onReceive(final Context context, final Intent intent) {
                lastElevationChartRoute = null;
            }
        });
        add429observer();

        findViewById(R.id.map_zoomin).setOnTouchListener(new RepeatOnHoldListener(500, v -> {
            if (mapFragment != null) {
                mapFragment.zoomInOut(true);
            }
        }));
        findViewById(R.id.map_zoomout).setOnTouchListener(new RepeatOnHoldListener(500, v -> {
            if (mapFragment != null) {
                mapFragment.zoomInOut(false);
            }
        }));

        refreshListChooser();

        // make map available on lock screen
        if (Settings.getBoolean(R.string.pref_mapOnLockScreen, false)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true);
            } else {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            }
        }
    }

    public AbstractMapFragment getMapFragment() {
        return mapFragment;
    }

    public List<GeoItemLayer<?>> getLayers() {
        return layers;
    }

    private void changeMapSource(final AbstractTileProvider newSource) {
        final AbstractTileProvider oldProvider = tileProvider;
        final AbstractMapFragment oldFragment = mapFragment;

        if (oldProvider != null && oldFragment != null) {
            oldFragment.prepareForTileSourceChange();
        }
        if (this.cacheReloadState == CacheReloadState.REFRESH) {
            //for refresh of already initialized map, save current zoom/center and restore in new map source
            saveCenterAndZoom();
            this.cacheReloadState = CacheReloadState.RESUME;
        }
        tileProvider = newSource;
        mapFragment = tileProvider.createMapFragment();
        Settings.setTileProvider(newSource); // store new tileProvider, so that next getRenderTheme retrieves correct tileProvider-specific theme


        if (oldFragment != null) {
            mapFragment.init(oldFragment.getCurrentZoom(), oldFragment.getCenter(), () -> onMapReadyTasks(newSource));
        } else {
            mapFragment.init(Settings.getMapZoom(viewModel.mapType.type), null, () -> onMapReadyTasks(newSource));
        }

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.mapViewFragment, mapFragment)
                .commit();
    }

    private void onMapReadyTasks(final AbstractTileProvider newSource) {
        TileProviderFactory.resetLanguages();
        mapFragment.setTileSource(newSource, false);
        Settings.setTileProvider(newSource);
        // map settings popup
        findViewById(R.id.map_settings_popup).setOnClickListener(v -> {
            // a quick second tap must not open another popup on top of the first one
            if (mapSettingsPopup != null && mapSettingsPopup.isShowing()) {
                return;
            }
            mapSettingsPopup = MapSettingsUtils.showSettingsPopup(this, viewModel.individualRoute.getValue(), this::refreshMapDataAfterSettingsChanged, this::routingModeChanged, this::compactIconModeChanged, () -> viewModel.configureProximityNotification(), viewModel.mapType.filterContext);
        });

        // routes / tracks popup
        findViewById(R.id.map_individualroute_popup).setOnClickListener(v -> routeTrackUtils.showPopup(viewModel.individualRoute.getValue(), viewModel::setTarget, this::showElevationChart));
        routeTrackUtils.updateRouteTrackButtonVisibility(findViewById(R.id.container_individualroute), viewModel.individualRoute.getValue());

        // react to mapType
        viewModel.coordsIndicator.setValue(null);
        reloadCachesAndWaypoints();

        // both maps have invalid values for bounding box in the beginning, so need to delay counting a bit
        ActivityMixin.postDelayed(this::refreshListChooser, 2000);

        // refresh options menu and routes/tracks display
        invalidateOptionsMenu();
        setMapRotation(Settings.getMapRotation());
    }

    private void reloadCachesAndWaypoints() {
        final boolean setDefaultCenterAndZoom = this.cacheReloadState == CacheReloadState.INITIALIZE;

        final UnifiedMapType mapType = viewModel.mapType;
        Log.d(LOGPRAEFIX + "reloadCachesAnddWaypoints, setZoom=" + setDefaultCenterAndZoom + ", mapType=" + mapType.type + ", filter=" + viewModel.mapType.filterContext);
        switch (mapType.type) {
            case UMTT_PlainMap:
                // restore last saved position and zoom
                if (setDefaultCenterAndZoom) {
                    mapFragment.setZoom(Settings.getMapZoom(viewModel.mapType.type));
                    mapFragment.setCenter(Settings.getMapCenter());
                }
                break;
            case UMTT_Viewport:
                // set bounds to given viewport
                if (setDefaultCenterAndZoom && mapType.viewport != null) {
                    mapFragment.setCenter(mapType.viewport.getCenter());
                    mapFragment.zoomToBounds(mapType.viewport);
                }
                if (!isTargetSet() && mapType.coords != null && mapType.viewport.contains(mapType.coords)) {
                    onReceiveTargetUpdate(new AbstractDialogFragment.TargetInfo(mapType.coords,
                            StringUtils.isNotBlank(mapType.title) ? mapType.title : "---"));
                }
                break;
            case UMTT_TargetGeocode: // can be either a cache or a waypoint
                // load cache/waypoint, focus map on it, and set it as target
                final Geocache cache = DataStore.loadCache(mapType.target, LoadFlags.LOAD_WAYPOINTS);
                if (cache != null) {
                    if (mapType.waypointId > 0) { // single waypoint mode: display waypoint only
                        viewModel.caches.write(false, Set::clear);
                        final Waypoint waypoint = cache.getWaypointById(mapType.waypointId);
                        if (waypoint != null) {
                            if (setDefaultCenterAndZoom) {
                                mapFragment.zoomToBounds(DataStore.getBounds(mapType.target, Settings.getZoomIncludingWaypoints()));
                                mapFragment.setCenter(waypoint.getCoords());
                            }
                            viewModel.waypoints.write(wps -> {
                                wps.clear();
                                wps.add(waypoint);
                            });
                            if (!isTargetSet()) {
                                onReceiveTargetUpdate(new AbstractDialogFragment.TargetInfo(waypoint.getCoords(), waypoint.getName()));
                            }
                        }
                    } else { // geocache mode: display ONLY geocache and its waypoints, if coordinates are available
                        final Geopoint cacheCoordinates = cache.getCoords();
                        final Waypoint firstWaypoint = cacheCoordinates == null ? cache.getFirstMatchingWaypoint(wp -> wp.getCoords() != null) : null;
                        final Geopoint currentCoordinates = null != firstWaypoint ? firstWaypoint.getCoords() : cacheCoordinates;

                        if (null != currentCoordinates) {
                            viewModel.caches.write(false, c -> {
                                c.clear();
                                // we can only display the cache if it has coordinates
                                if (null != cacheCoordinates) {
                                    c.add(cache);
                                }
                            });

                            viewModel.waypoints.write(wps -> {
                                wps.clear();
                                final Set<Waypoint> waypoints = new HashSet<>(cache.getWaypoints());
                                MapUtils.filter(waypoints, getFilterContext());
                                wps.addAll(waypoints);
                            });

                            if (setDefaultCenterAndZoom) {
                                // for cache with no coordinates (generated waypoints), we want to zoom to the waypoints
                                final boolean zoomToWaypoints = null == cacheCoordinates || Settings.getZoomIncludingWaypoints();
                                mapFragment.zoomToBounds(DataStore.getBounds(mapType.target, zoomToWaypoints));
                                mapFragment.setCenter(currentCoordinates);
                            }

                            if (!isTargetSet()) {
                                onReceiveTargetUpdate(new AbstractDialogFragment.TargetInfo(currentCoordinates, cache.getGeocode()));
                            }
                        }
                    }
                    viewModel.waypoints.notifyDataChanged();
                }
                break;
            case UMTT_TargetCoords:
            case UMTT_SelectCoords:
                // set given coords as map center
                if (setDefaultCenterAndZoom) {
                    mapFragment.setCenter(mapType.coords);
                }
                viewModel.coordsIndicator.setValue(mapType.coords);
                break;
            case UMTT_List:
                // load list of caches belonging to list and scale map to see them all
                final AtomicReference<Viewport> viewport3 = new AtomicReference<>();
                AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> {
                    final GeocacheFilter filter = GeocacheFilter.createAnd(mapType.filterContext.get(), NamedFilter.getFilterbyId(mapType.fromNamedFilter));
                    final SearchResult searchResult = DataStore.getBatchOfStoredCaches(null, mapType.fromList, filter, null, false, -1);
                    viewport3.set(DataStore.getBounds(searchResult.getGeocodes(), Settings.getZoomIncludingWaypoints()));
                    replaceSearchResultByGeocaches(searchResult);
                }, () -> {
                    // map fragment may have been destroyed meanwhile (e.g. by opening another map)
                    if (mapFragment != null && viewport3.get() != null) {
                        if (setDefaultCenterAndZoom) {
                            restoreOrSetViewport(viewport3.get());
                        }
                        refreshMapData(true);
                    }
                });
                break;
            case UMTT_SearchResult:
                // load list of caches and scale map to see them all
                final AtomicReference<Viewport> viewport2 = new AtomicReference<>();
                AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> {
                    viewport2.set(DataStore.getBounds(mapType.searchResult.getGeocodes(), Settings.getZoomIncludingWaypoints()));
                    replaceSearchResultByGeocaches(mapType.searchResult);
                }, () -> {
                    // map fragment may have been destroyed meanwhile (e.g. by opening another map)
                    if (mapFragment != null && viewport2.get() != null) {
                        if (setDefaultCenterAndZoom) {
                            restoreOrSetViewport(viewport2.get());
                        }

                        if (mapType.coords != null) {
                            if (setDefaultCenterAndZoom) {
                                mapFragment.setCenter(mapType.coords);
                            }
                            viewModel.coordsIndicator.setValue(mapType.coords);
                        }
                        refreshMapData(true);
                    }
                });
                break;
            default:
                // nothing to do
                break;
        }

        if (this.cacheReloadState == CacheReloadState.RESUME) {
            mapFragment.setZoom(Settings.getMapZoom(viewModel.mapType.type));
            mapFragment.setCenter(Settings.getMapCenter());
        }
        //reset cacheReloadState
        this.cacheReloadState = CacheReloadState.REFRESH;

        refreshListChooser();

        // only initialize loadInBackgroundHandler if caches should actually be loaded
        if (mapType.enableLiveMap()) {
            refreshMapData(true);
        }
        viewModel.liveMapHandler.setEnabled(mapType.enableLiveMap());
    }

    private void restoreOrSetViewport(final Viewport vp) {
        final Geopoint storedMapCenter = Settings.getMapCenter();
        if (Settings.getBoolean(R.string.pref_autozoom_consider_lastcenter, false) && vp.contains(storedMapCenter)) {
            mapFragment.setCenter(storedMapCenter);
        } else {
            mapFragment.zoomToBounds(vp);
        }
    }

    private void handleGeocodeChangedBroadcastReceived(final String geocode) {
        //add info from cache to viewmodel
        final Geocache changedCache = DataStore.loadCache(geocode, LoadFlags.LOAD_CACHE_OR_DB);
        if (changedCache == null || changedCache.getCoords() == null) {
            viewModel.caches.write(caches -> {
                caches.removeIf(c -> c.getGeocode().equals(geocode));
            });
            return;
        }

        viewModel.caches.write(caches -> {
            //need to remove first to ensure cache is really swapped ("Geocache" uses an id-only "equals()" function)
            caches.remove(changedCache);
            caches.add(changedCache);
        });
        final List<Waypoint> cacheWaypoints = DataStore.loadWaypoints(geocode);
        if (cacheWaypoints != null) {
            viewModel.waypoints.write(waypoints -> waypoints.addAll(cacheWaypoints));
        }

        if (viewModel.mapType.fromList != 0) {
            if (changedCache.getLists().contains(viewModel.mapType.fromList)) {
                AbstractList.getListById(viewModel.mapType.fromList).updateNumberOfCaches();
            }
        }

        //call reload logic -> this will reapply filters and such
        reloadCachesAndWaypoints();
    }

    private void compactIconModeChanged(final int newValue) {
        Settings.setCompactIconMode(newValue);
        viewModel.caches.notifyDataChanged(true); // TODO: necessary?
    }

    private LiveMapGeocacheLoader.LoadState oldStatus;

    public void setLiveLoadStatus(final LiveMapGeocacheLoader.LiveDataState observedStatus) {
        Log.d(LOGPRAEFIX + "set progress to " + observedStatus.loadState);
        refreshLiveStatusView();
    }

    private void refreshLiveStatusView() {

        final LiveMapGeocacheLoader.LiveDataState status = viewModel.liveLoadStatus.getValue();
        final Viewport viewport = viewModel.viewport.getValue();
        final LinearProgressIndicator spinner = findViewById(R.id.map_progressbar);
        final ImageView liveMapStatus = findViewById(R.id.live_map_status);

        if (spinner == null || liveMapStatus == null || status == null || !Viewport.isValid(viewport)) {
            return;
        }
        liveMapStatus.setOnClickListener(v -> showLiveStatusDialog());

        // hide status if we are live
        if (!TRUE.equals(viewModel.transientIsLiveEnabled.getValue()) && !status.handoffPartial) {
            spinner.setVisibility(View.GONE);
            liveMapStatus.setVisibility(View.GONE);
            return;
        }
        // set live map status
        if (status.isError() || status.isPartial(viewport)) {
            liveMapStatus.setImageResource(status.isError() ? R.drawable.ic_menu_error : R.drawable.ic_menu_partial);
            liveMapStatus.getBackground().setTint(getResources().getColor(status.isError() ? R.color.cacheMarker_archived : R.color.osm_zoomcontrol));
            liveMapStatus.setVisibility(View.VISIBLE);
        } else {
            liveMapStatus.setVisibility(View.GONE);
        }
        // set spinner
        switch (status.loadState) {
            case RUNNING:
                spinner.setVisibility(View.VISIBLE);
                spinner.setIndeterminate(true);
                break;
            case STOPPED:
                spinner.setVisibility(View.GONE);
                break;
            case REQUESTED:
                spinner.setVisibility(View.VISIBLE);
                spinner.setIndeterminate(false);
                if (oldStatus != status.loadState) {
                    final CountDownTimer timer = new CountDownTimer(LiveMapGeocacheLoader.PROCESS_DELAY, 20) {
                        @Override
                        public void onTick(final long millisUntilFinished) {
                            spinner.setProgress((int) ((LiveMapGeocacheLoader.PROCESS_DELAY - millisUntilFinished) * 100 / LiveMapGeocacheLoader.PROCESS_DELAY));
                        }

                        @Override
                        public void onFinish() {
                            spinner.setProgress(100);
                        }
                    };
                    timer.start();
                }
                break;
            default:
                break;
        }
        oldStatus = status.loadState;
    }

    private void showLiveStatusDialog() {

        final Viewport viewport = viewModel.viewport.getValue();
        final LiveMapGeocacheLoader.LiveDataState status = viewModel.liveLoadStatus.getValue();
        if (viewport == null || status == null) {
            return;
        }

        // build message
        final StringBuilder errors = new StringBuilder();
        final StringBuilder partials = new StringBuilder();
        final StringBuilder normals = new StringBuilder();
        for (LiveMapGeocacheLoader.ConnectorState data : status.connectorStates.values()) {
            if (data.isError()) {
                errors.append("\n- ").append(data.toUserDisplayableStringWithMarkup());
            } else if (data.isPartialFor(viewport)) {
                partials.append("\n- ").append(data.toUserDisplayableStringWithMarkup());
            } else {
                normals.append("\n- ").append(data.toUserDisplayableStringWithMarkup());
            }
        }
        final String errorMsg = errors.length() == 0 ? null : LocalizationUtils.getString(R.string.live_map_status_error, errors);
        final String partialMsg = partials.length() == 0 ? null : LocalizationUtils.getString(R.string.live_map_status_partial, partials);
        final String normalMsg = normals.length() == 0 ? null : LocalizationUtils.getString(R.string.live_map_status_normal, normals);
        final String mapLimitMsg = status.handoffPartial ? LocalizationUtils.getString(R.string.live_map_status_map_limit) : null;
        final String msgWithMarkup = TextUtils.join(Arrays.asList(errorMsg, partialMsg, normalMsg, mapLimitMsg), s -> s, "\n\n").toString();
        final CharSequence msg = TextParam.text(msgWithMarkup).setMarkdown(true).getText(null);

        SimpleDialog.ofContext(this).setMessage(TextParam.text(msg)).show();
    }


    public static void refreshWaypoints(final UnifiedMapViewModel viewModel) {

        if (viewModel.mapType.type == UMTT_TargetGeocode) { // single waypoint mode. No refresh in this case
            return;
        }
        final GeocacheFilter filter = viewModel.mapType.filterContext.get();
        final Viewport viewport = viewModel.viewport.getValue();

        Schedulers.io().scheduleDirect(() -> {
            final Set<Waypoint> waypoints = new HashSet<>();

            if (viewModel.mapType.hasTarget()) {
                waypoints.addAll(viewModel.caches.readWithResult(caches -> {
                    final Set<Waypoint> wpSet = new HashSet<>();
                    final Geocache cache = DataStore.loadCache(viewModel.mapType.target, LoadFlags.LOAD_WAYPOINTS);
                    if (cache != null) {
                        wpSet.addAll(cache.getWaypoints());
                    }
                    return wpSet;
                }));
            }

            if (viewModel.caches.readWithResult(viewport::count) < Settings.getWayPointsThreshold()) {
                // should all waypoints be displayed or just the ones from visible caches?
                if (viewModel.mapType.enableLiveMap()) {
                    waypoints.addAll(DataStore.loadWaypoints(viewport));
                } else {
                    waypoints.addAll(viewModel.caches.readWithResult(caches -> {
                        final Set<Waypoint> wpSet = new HashSet<>();
                        for (final Geocache c : caches) {
                            wpSet.addAll(c.getWaypoints());
                        }
                        return wpSet;
                    }));
                }
            }

            //filter waypoints
            MapUtils.filter(waypoints, filter);
            viewModel.waypoints.write(wps -> {
                wps.clear();
                wps.addAll(waypoints);
            });
        });
    }

    public void replaceSearchResultByGeocaches(final SearchResult searchResult) {
        Log.d(LOGPRAEFIX + "replace " + searchResult.getGeocodes());
        viewModel.caches.write(true, Set::clear);
        final Set<Geocache> geocaches = DataStore.loadCaches(searchResult.getGeocodes(), LoadFlags.LOAD_CACHE_OR_DB);
        CommonUtils.filterCollection(geocaches, cache -> cache != null && cache.getCoords() != null);
        final int mapCacheLimit = Settings.getMapCacheLimit();
        final boolean handoffPartial = mapCacheLimit > 0 && geocaches.size() > mapCacheLimit;
        if (handoffPartial) {
            viewModel.liveLoadStatus.postValue(new LiveMapGeocacheLoader.LiveDataState(LiveMapGeocacheLoader.LoadState.STOPPED, null, null, true));
            final Set<Geocache> limitedCaches = geocaches.stream().limit(mapCacheLimit).collect(Collectors.toSet());
            geocaches.clear();
            geocaches.addAll(limitedCaches);
        }
        if (!geocaches.isEmpty()) {
            viewModel.caches.write(true, caches -> { // use post to make it background capable
                caches.addAll(geocaches);
            });
        }
    }

    @NonNull
    private String calculateTitle() {
        if (TRUE.equals(viewModel.transientIsLiveEnabled.getValue())) {
            return LocalizationUtils.getString(R.string.map_live);
        }
        if (viewModel.mapType.type == UMTT_TargetGeocode) {
            final Geocache cache = DataStore.loadCache(viewModel.mapType.target, LoadFlags.LOAD_CACHE_OR_DB);
            if (cache != null && cache.getCoords() != null) {
                return StringUtils.defaultIfBlank(cache.getName(), "");
            }
        }
        return StringUtils.defaultIfEmpty(viewModel.mapType.title, LocalizationUtils.getString(R.string.map_offline));
    }

    private void refreshListChooser() {
        //try to get count of visible caches
        int visibleCaches = 0;
        if (mapFragment != null && mapFragment.getViewport() != null && viewModel != null) {
            visibleCaches = viewModel.caches.readWithResult(mapFragment.getViewport()::count);
        }

        if (viewModel.mapType.fromList != 0) {
            //List
            listChooser.setList(viewModel.mapType.fromList, viewModel.mapType.fromNamedFilter, visibleCaches, false);
        } else if (viewModel.mapType.type == UMTT_TargetGeocode) {
            //single cache
            final Geocache targetCache = getCurrentTargetCache();
            if (targetCache != null) {
                listChooser.setDirect(calculateTitle(), Formatter.formatMapSubtitle(targetCache));
            } else {
                listChooser.setDirect(calculateTitle(), visibleCaches);
            }
        } else {
            //all others, e.g. "Live"
            listChooser.setDirect(calculateTitle(), visibleCaches);
        }

        final boolean newForceCompactIcons = CompactIconModeUtils.forceCompactIconMode(visibleCaches);
        if (newForceCompactIcons != forceCompactIcons) {
            forceCompactIcons = newForceCompactIcons;
            refreshMapData(false);
        }
    }

    /**
     * centers map on coords given + resets "followMyLocation" state
     **/
    private void centerMap(final Geopoint geopoint) {
        viewModel.followMyLocation.setValue(false);
        mapFragment.setCenter(geopoint);
    }

    private void initFollowMyLocation(final boolean followMyLocation) {
        synchronized (inFollowMyLocation) {
            if (mapFragment == null || inFollowMyLocation[0] > 0) {
                return;
            }
            inFollowMyLocation[0]++;
        }
        Settings.setFollowMyLocation(followMyLocation);

        final ImageButton followMyLocationButton = findViewById(R.id.map_followmylocation_btn);
        if (followMyLocationButton != null) { // can be null after screen rotation
            followMyLocationButton.setImageResource(followMyLocation ? R.drawable.map_followmylocation_btn : R.drawable.map_followmylocation_off_btn);
            followMyLocationButton.setOnClickListener(v -> viewModel.followMyLocation.setValue(Boolean.FALSE.equals(viewModel.followMyLocation.getValue())));
        }

        if (followMyLocation) {
            final Location currentLocation = LocationDataProvider.getInstance().currentGeo(); // get location even if none was delivered to the view-model yet
            mapFragment.setCenter(new Geopoint(currentLocation.getLatitude(), currentLocation.getLongitude()));
        }
        checkDrivingMode();
        synchronized (inFollowMyLocation) {
            inFollowMyLocation[0]--;
        }
    }

    private void handleLocUpdate(final LocUpdater.LocationWrapper locationWrapper) {
        // no need to handle location update if map fragment is gone
        if (mapFragment == null) {
            return;
        }

        final int mapRotation = Settings.getMapRotation();
        if (locationWrapper.needsRepaintForHeading && (mapRotation == MAPROTATION_AUTO_LOWPOWER || mapRotation == MAPROTATION_AUTO_PRECISE)) {
            mapFragment.setBearing(locationWrapper.heading);
        }

        if (locationWrapper.needsRepaintForDistanceOrAccuracy && TRUE.equals(viewModel.followMyLocation.getValue())) {
            mapFragment.setCenter(new Geopoint(locationWrapper.location));

            if (viewModel.proximityNotification.getValue() != null) {
                viewModel.proximityNotification.getValue().checkDistance(getClosestDistanceInM(new Geopoint(locationWrapper.location.getLatitude(), locationWrapper.location.getLongitude()), viewModel));
            }
        }

        if (elevationChartUtils != null) {
            elevationChartUtils.showPositionOnTrack(new Geopoint(locationWrapper.location.getLatitude(), locationWrapper.location.getLongitude()));
        }
    }

    private void checkDrivingMode() {
        final int mapRotation = Settings.getMapRotation();
        final boolean shouldBeInDrivingMode = TRUE.equals(viewModel.followMyLocation.getValue()) && (mapRotation == MAPROTATION_AUTO_LOWPOWER || mapRotation == MAPROTATION_AUTO_PRECISE);
        mapFragment.setDrivingMode(shouldBeInDrivingMode);
    }

    // ========================================================================
    // Routes, tracks and targets handling

    private void routingModeChanged(final RoutingMode newValue) {
        Settings.setRoutingMode(newValue);
        if ((null != viewModel.individualRoute && viewModel.individualRoute.getValue().getNumSegments() > 0) || null != viewModel.getTracks()) {
            ViewUtils.showShortToast(this, R.string.brouter_recalculating);
        }
        viewModel.reloadIndividualRoute();
        viewModel.reloadTracks(routeTrackUtils);
        if (navigationTargetLayer != null) {
            navigationTargetLayer.triggerRepaint();
        }
    }

    @Nullable
    public Geocache getCurrentTargetCache() {
        final UnifiedMapViewModel.Target target = viewModel.target.getValue();
        if (target != null && StringUtils.isNotBlank(target.geocode)) {
            return DataStore.loadCache(target.geocode, LoadFlags.LOAD_CACHE_OR_DB);
        }
        return null;
    }

    // glue method for old map
    // can be removed when removing CGeoMap and NewMap, routeTrackUtils need to be adapted then
    @SuppressWarnings("unused")
    private void centerMap(final double latitude, final double longitude, final Viewport viewport) {
        centerMap(new Geopoint(latitude, longitude)); // todo consider viewport
    }

    private void updateRouteTrackButtonVisibility() {
        routeTrackUtils.updateRouteTrackButtonVisibility(findViewById(R.id.container_individualroute), viewModel.individualRoute.getValue(), viewModel.getTracks());
    }

    private boolean isTargetSet() {
        return viewModel.target.getValue() != null && (viewModel.target.getValue().geopoint != null || !StringUtils.isEmpty(viewModel.target.getValue().geocode));
    }

    // ========================================================================
    // Bottom navigation methods

    @Override
    public int getSelectedBottomItemId() {
        return viewModel == null || viewModel.mapType == null || viewModel.mapType.type == UMTT_PlainMap ||
                viewModel.mapType.type == UMTT_Viewport || viewModel.mapType.type == UMTT_List || viewModel.mapType.type == UMTT_TargetCoords || viewModel.mapType.type == UMTT_SelectCoords ? MENU_MAP : MENU_HIDE_NAVIGATIONBAR;
    }

    // ========================================================================
    // Menu handling

    @Override
    public boolean onPrepareOptionsMenu(final Menu menu) {
        final boolean result = super.onPrepareOptionsMenu(menu);
        TileProviderFactory.addMapViewLanguageMenuItems(menu);
        ViewUtils.extendMenuActionBarDisplayItemCount(this, menu);
        HistoryTrackUtils.onPrepareOptionsMenu(menu);

        // Avoid blocking UI thread by not calling DataStore.loadCache() directly here.
        // Instead load cache data asynchronously if a target geocode is set and
        // update menu items on the UI thread when the load completes.
        final UnifiedMapViewModel.Target target = viewModel.target.getValue();
        final MenuItem hintItem = menu.findItem(R.id.menu_hint);
        final MenuItem logVisitItem = menu.findItem(R.id.menu_log_visit);
        final MenuItem logVisitOfflineItem = menu.findItem(R.id.menu_log_visit_offline);
        hintItem.setVisible(false);
        logVisitItem.setVisible(false);
        logVisitOfflineItem.setVisible(false);

        if (target != null && StringUtils.isNotBlank(target.geocode)) {
            // hide until we know the cache details
            final String geocode = target.geocode;
            AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> {
                        Geocache dbCache = DataStore.loadCache(geocode, LoadFlags.LOAD_CACHE_ONLY);
                        if (dbCache == null) {
                            dbCache = DataStore.loadCacheTexts(geocode);
                        }
                        return dbCache;
                    },
                    cache -> {
                        // ensure target did not change while we were loading
                        final UnifiedMapViewModel.Target currentTarget = viewModel.target.getValue();
                        if (currentTarget == null || !Strings.CS.equals(currentTarget.geocode, geocode)) {
                            return;
                        }

                        // show hint if cache is detailed
                        final CharSequence title = CacheUtils.getHintTitleAndMessage(cache).first;
                        final boolean showHintButton = StringUtils.isNotEmpty(title);
                        hintItem.setEnabled(showHintButton);
                        hintItem.setVisible(showHintButton);

                        LoggingUI.onPrepareOptionsMenu(menu, cache);
                        MenuUtils.tintToolbarAndOverflowIconsAndTitles(menu);
                    });
        }

        // init followMyLocation
        initFollowMyLocation(TRUE.equals(viewModel.followMyLocation.getValue()));

        // live map mode
        final MenuItem itemMapLive = menu.findItem(R.id.menu_map_live);
        ToggleItemType.LIVE_MODE.toggleMenuItem(itemMapLive, TRUE.equals(viewModel.transientIsLiveEnabled.getValue()));
        itemMapLive.setVisible(true);

        ToggleItemType.NAMED_FILTERS.toggleMenuItem(toolbarMenu.findItem(R.id.menu_marker), Settings.isConditionalCacheMarkersEnabled());

        // map rotation state
        final int mapRotation = Settings.getMapRotation();
        switch (mapRotation) {
            case MAPROTATION_OFF:
                menu.findItem(R.id.menu_map_rotation_off).setChecked(true);
                break;
            case MAPROTATION_MANUAL:
                menu.findItem(R.id.menu_map_rotation_manual).setChecked(true);
                break;
            case MAPROTATION_AUTO_LOWPOWER:
                menu.findItem(R.id.menu_map_rotation_auto_lowpower).setChecked(true);
                break;
            case MAPROTATION_AUTO_PRECISE:
                menu.findItem(R.id.menu_map_rotation_auto_precise).setChecked(true);
                break;
            default:
                break;
        }
        menu.findItem(R.id.menu_map_rotation_auto_precise).setVisible(true); // UnifiedMap supports high precision auto-rotate

        // map and theming options
        // disabled until the map has finished loading (menu gets refreshed by onMapReadyTasks)
        final boolean mapReady = mapFragment != null && mapFragment.isMapReady();
        menu.findItem(R.id.menu_theme_mode).setVisible(tileProvider.supportsThemes()).setEnabled(mapReady);
        menu.findItem(R.id.menu_theme_options).setVisible(tileProvider.supportsThemeOptions()).setEnabled(mapReady);

        menu.findItem(R.id.menu_as_list).setVisible(true);

        MenuUtils.tintToolbarAndOverflowIconsAndTitles(menu);

        return result;
    }

    @Override
    public boolean onCreateOptionsMenu(@NonNull final Menu menu) {
        final boolean result = super.onCreateOptionsMenu(menu);
        getMenuInflater().inflate(R.menu.map_activity, menu);
        FilterUtils.initializeFilterMenu(this, R.id.menu_filter, R.id.menu_marker, this);

        MenuUtils.enableIconsInOverflowMenu(menu);
        this.toolbarMenu = menu;
        initializeLongClicks();
        return result;
    }

    private void clearTrailHistory() {
        PositionHistory positionHistory = viewModel.positionHistory.getValue();
        if (positionHistory == null) {
            positionHistory = new PositionHistory();
        }
        positionHistory.reset();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull final MenuItem item) {
        final int id = item.getItemId();
        if (id == android.R.id.home) {
            startActivity(new Intent(this, AboutActivity.class));
        } else if (id == R.id.menu_map_live) {
            if (viewModel.mapType.enableLiveMap()) {
                Settings.setLiveMap(!Settings.isLiveMap());
                viewModel.transientIsLiveEnabled.setValue(Settings.isLiveMap());
                ActivityMixin.invalidateOptionsMenu(this);
                refreshListChooser();
                if (TRUE.equals(viewModel.transientIsLiveEnabled.getValue())) {
                    reloadCachesAndWaypoints();
                }
            } else {
                viewModel.mapType = UnifiedMapType.getPlainMapWithTarget(viewModel.mapType);
                viewModel.transientIsLiveEnabled.setValue(true);
                Settings.setLiveMap(true);
                refreshListChooser();
                MapUtils.updateFilterBar(this, viewModel.mapType.filterContext);
                updateSelectedBottomNavItemId();
                saveCenterAndZoom();
                final Geopoint coordsIndicator = viewModel.coordsIndicator.getValue();
                onMapReadyTasks(tileProvider);
                viewModel.coordsIndicator.setValue(coordsIndicator);
            }
            //refresh live status view
            refreshLiveStatusView();
        } else if (id == R.id.menu_map_rotation_off) {
            setMapRotation(MAPROTATION_OFF);
        } else if (id == R.id.menu_map_rotation_manual) {
            setMapRotation(MAPROTATION_MANUAL);
        } else if (id == R.id.menu_map_rotation_auto_lowpower) {
            setMapRotation(MAPROTATION_AUTO_LOWPOWER);
        } else if (id == R.id.menu_map_rotation_auto_precise) {
            setMapRotation(MAPROTATION_AUTO_PRECISE);
        } else if (id == R.id.menu_check_routingdata) {
            final Viewport vp = mapFragment.getViewportNonNull();
            MapUtils.checkRoutingData(this, vp.getLatitudeMin(), vp.getLongitudeMin(), vp.getLatitudeMax(), vp.getLongitudeMax());
        } else if (id == R.id.menu_check_hillshadingdata) {
            final Viewport vp = mapFragment.getViewportNonNull();
            MapUtils.checkHillshadingData(this, vp.getLatitudeMin(), vp.getLongitudeMin(), vp.getLatitudeMax(), vp.getLongitudeMax());
        } else if (HistoryTrackUtils.onOptionsItemSelected(this, id, () -> viewModel.positionHistory.setValue(viewModel.positionHistory.getValue()), this::clearTrailHistory)
                || DownloaderUtils.onOptionsItemSelected(this, id)) {
            return true;
        } else if (id == R.id.menu_filter) {
            FilterUtils.onClickFilterMenu(this);
        } else if (id == R.id.menu_marker) {
            showNamedFilterActivateDeactivate();
        } else if (id == R.id.menu_store_caches) {
            final List<Geocache> list = viewModel.caches.readWithResult(caches ->
                    mapFragment.getViewport().filter(caches));
            new TargetDistanceComparator(LocationDataProvider.getInstance().currentGeo().getCoords()).sort(list);
            CacheDownloaderService.downloadCaches(this, Geocache.getGeocodes(list, new ArrayList<>()), false, false, () -> viewModel.caches.notifyDataChanged(false));
        } else if (id == R.id.menu_hint) {
            boolean hintIsAvailable = false;
            final Geocache targetCache = getCurrentTargetCache();
            if (targetCache != null) {
                final Pair<CharSequence, CharSequence> hintTitleAndMessage = CacheUtils.getHintTitleAndMessage(targetCache);
                if (StringUtils.isNotEmpty(hintTitleAndMessage.second)) {
                    hintIsAvailable = true;
                    SimpleDialog.ofContext(this).setTitle(TextParam.text(hintTitleAndMessage.first)).setMessage(TextParam.text(hintTitleAndMessage.second)).show();
                }
            }

            if (!hintIsAvailable) {
                SimpleDialog.ofContext(this).setTitle(R.string.cache_hint).setMessage(TextParam.id(R.string.cache_hint_not_available)).show();
            }
        } else if (id == R.id.menu_theme_mode) {
            mapFragment.selectTheme(this);
        } else if (id == R.id.menu_theme_options) {
            mapFragment.selectThemeOptions(this);
        } else if (id == R.id.menu_routetrack) {
            routeTrackUtils.showPopup(viewModel.individualRoute.getValue(), viewModel::setTarget, this::showElevationChart);
        } else if (id == R.id.menu_select_mapview) {
            // dynamically create submenu to reflect possible changes in map sources
            final View v = findViewById(R.id.menu_select_mapview);
            if (v != null) {
                final PopupMenu menu = new PopupMenu(this, v, Gravity.TOP);
                menu.inflate(R.menu.map_mapview);
                DownloaderUtils.addManageOfflineDataMenu(this, menu.getMenu().findItem(R.id.menu_manage_offline_data));
                TileProviderFactory.addMapviewMenuItems(this, menu);
                TileOverlayMenuHelper.addMenuItems(menu.getMenu());
                menu.setOnMenuItemClickListener(this::onOptionsItemSelected);
                menu.setForceShowIcon(true);
                menu.show();
            }
        } else if (id == R.id.menu_as_list) {
            final Collection<Geocache> caches = viewModel.caches.readWithResult(vmCaches ->
                    mapFragment.getViewport().filter(vmCaches));
            CacheListActivity.startActivityMap(this, new SearchResult(caches));
        } else if (id == R.id.menu_grayscale) {
            Settings.setMapGrayscale(!Settings.getMapGrayscale());
            item.setChecked(Settings.getMapGrayscale());
            changeMapSource(mapFragment.currentTileProvider);
        } else if (id == R.id.menu_hillshading) {
            Settings.setMapShadingShowLayer(!Settings.getMapShadingShowLayer());
            item.setChecked(Settings.getMapShadingShowLayer());
            changeMapSource(mapFragment.currentTileProvider);
        } else if (id == R.id.menu_backgroundmap) {
            Settings.setMapBackgroundMapLayer(!Settings.getMapBackgroundMapLayer());
            item.setChecked(Settings.getMapBackgroundMapLayer());
            changeMapSource(mapFragment.currentTileProvider);
        } else if (TileOverlayMenuHelper.getOverlayKey(id) != null) {
            // checked before the dynamic block below, so that an overlay can never be shadowed by a map source or language id
            final String overlayKey = TileOverlayMenuHelper.getOverlayKey(id);
            final boolean enabled = !TileOverlays.isEnabled(overlayKey);
            TileOverlays.setEnabled(overlayKey, enabled);
            item.setChecked(enabled);
            changeMapSource(mapFragment.currentTileProvider);
        } else { // dynamic submenus: Map language, Map source
            final String language = TileProviderFactory.getLanguage(id);
            final AbstractTileProvider tileProviderLocal = TileProviderFactory.getTileProvider(id);
            if (language != null || id == MAP_LANGUAGE_DEFAULT_ID) {
                item.setChecked(true);
                Settings.setMapLanguage(language);
                mapFragment.setPreferredLanguage(language);
            } else if (tileProviderLocal != null) {
                item.setChecked(true);
                Settings.setPreviousTileProvider(tileProvider);
                changeMapSource(tileProviderLocal);
            }

            if (mapFragment.onOptionsItemSelected(item)) {
                return true;
            } else if (LoggingUI.isMenuItemSelected(item)) {
                final Geocache targetCache = getCurrentTargetCache();
                if (targetCache != null) {
                    return LoggingUI.onMenuItemSelected(item, this, targetCache, null);
                }
            }
            return super.onOptionsItemSelected(item);
        }
        MenuUtils.tintToolbarAndOverflowIconsAndTitles(toolbarMenu);
        return true;
    }

    // ========================================================================
    // zoom, bearing & heading methods

    private void saveCenterAndZoom() {
        Settings.setMapZoom(viewModel.mapType.type, mapFragment.getCurrentZoom());
        Settings.setMapCenter(mapFragment.getCenter());
    }

    void setMapRotation(final int mapRotation) {
        Settings.setMapRotation(mapRotation);
        mapFragment.setMapRotation(mapRotation);
        invalidateOptionsMenu();
        ViewUtils.setVisibility(findViewById(R.id.map_compassrose), mapRotation == MAPROTATION_OFF ? View.GONE : View.VISIBLE);
        checkDrivingMode();
    }

    /** to be called by map fragments' observers for zoom level change */
    public void notifyZoomLevel(final float zoomLevel) {
        AndroidRxUtils.runOnUi(() -> viewModel.notifyZoomLevel(zoomLevel));
    }

    // ========================================================================

    @Override
    protected void onActivityResult(final int requestCode, final int resultCode, final Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        this.routeTrackUtils.onActivityResult(requestCode, resultCode, data);

        if (requestCode == GeocacheFilterActivity.REQUEST_SELECT_FILTER && resultCode == Activity.RESULT_OK) {
            viewModel.mapType.filterContext = data.getParcelableExtra(EXTRA_FILTER_CONTEXT);
            refreshMapData(true);
        } else if (requestCode == REQUEST_CODE_LOG && resultCode == Activity.RESULT_OK && data != null) {
            ShareUtils.showLogPostedSnackbar(this, data, findViewById(R.id.activity_navigationBar));
        }
    }

    @Override
    public void onReceiveTargetUpdate(final AbstractDialogFragment.TargetInfo targetInfo) {
        if (Settings.isAutotargetIndividualRoute()) {
            Settings.setAutotargetIndividualRoute(false);
            ViewUtils.showShortToast(this, R.string.map_disable_autotarget_individual_route);
        }
        viewModel.setTarget(targetInfo.coords, targetInfo.geocode);
    }

    // ========================================================================
    // Filter related methods

    @Override
    public void showFilterMenu() {
        final Collection<Geocache> filteredList = viewModel.caches.getListCopy();

        GeocacheFilterActivity.selectFilter(
                this,
                viewModel.mapType.filterContext,
                filteredList, true);
    }

    @Override
    public boolean showSavedFilterList() {
        FilterUtils.openDialogSelectGeocacheFilter(this,
                TextParam.id(R.string.cache_filter_storage_select_title),
                viewModel.mapType.filterContext,
                selectedFilter -> {
                    refreshWithFilter(viewModel.mapType.filterContext.get());
                });
        return true;
    }

    @Override
    public boolean showNamedFilterActivateDeactivate() {
        FilterUtils.openDialogActivateMarkers(this);
        return true;
    }

    @Override
    public void refreshWithFilter(final GeocacheFilter filter) {
        viewModel.mapType.filterContext.set(filter);
        reloadCachesAndWaypoints();
        MapUtils.updateFilterBar(this, viewModel.mapType.filterContext);
    }

    protected GeocacheFilterContext getFilterContext() {
        return viewModel.mapType.filterContext;
    }

    private void refreshMapDataAfterSettingsChanged(final boolean circlesSwitched, final boolean filterChanged) {
        // parameter "circlesSwitched" is required for being called by showSettingsPopup only; can be removed after removing old map implementations
        if (!viewModel.liveMapHandler.isEnabled() && filterChanged) {
            reloadCachesAndWaypoints();
        }
        refreshMapData(filterChanged);
    }

    private void refreshMapData(final boolean filterChanged) {
        Log.d(LOGPRAEFIX + "refreshMapData:filterChanged=" + filterChanged + ", mapType=" + viewModel.mapType.type + ", filter=" + viewModel.mapType.filterContext);
        //FIRST set filter in liveMapHandler (to prevent it from delivering results from old outdated filter)
        if (filterChanged) {
            viewModel.liveMapHandler.setFilter(viewModel.mapType.filterContext.get());
        }
        //THEN filter already existing caches
        viewModel.caches.write(false, caches -> MapUtils.filter(caches, viewModel.mapType.filterContext));
        viewModel.waypoints.notifyDataChanged();
        if (filterChanged) {
            MapUtils.updateFilterBar(this, viewModel.mapType.filterContext);
        }
    }

    // ========================================================================
    // Map tap handling

    public void onTap(final int latitudeE6, final int longitudeE6, final int x, final int y, final boolean isLongTap) {

        final Geopoint touchedPoint = Geopoint.forE6(latitudeE6, longitudeE6);

        // lookup elements touched by this
        final LinkedList<MapSelectableItem> result = new LinkedList<>();
        final Set<String> touchedKeys = clickableItemsLayer.getTouched(Geopoint.forE6(latitudeE6, longitudeE6));
        final Set<String> missedKeys = new HashSet<>();

        for (String key : touchedKeys) {

            if (key.startsWith(UnifiedMapViewModel.CACHE_KEY_PREFIX)) {
                final String geocode = key.substring(UnifiedMapViewModel.CACHE_KEY_PREFIX.length());

                Geocache temp = DataStore.loadCache(geocode, LoadFlags.LOAD_CACHE_OR_DB);
                //if not in CacheCache, try viewmodel cache. See #17492
                if (temp == null) {
                    temp = viewModel.caches.readWithResult(caches ->
                        IterableUtils.find(caches, cache -> geocode.equals(cache.getGeocode())));
                    //If found in viewmodel cache but not in CacheCache,
                    //-> then put into CacheCache for usage by Cache-Popup (popup will fail otherwise)
                    if (temp != null) {
                        DataStore.saveCache(temp, EnumSet.of(LoadFlags.SaveFlag.CACHE));
                    }
                }
                if (temp != null) {
                    result.add(new MapSelectableItem(new RouteItem(temp)));
                } else {
                    result.add(new MapSelectableItem(null, geocode, "Geocache data missing", -1));
                }
            } else if (key.startsWith(UnifiedMapViewModel.COORDSPOINT_KEY_PREFIX) && isLongTap) { // only consider when tap was a longTap
                final String identifier = key.substring(UnifiedMapViewModel.COORDSPOINT_KEY_PREFIX.length());

                boolean found = false;
                for (RouteItem item : viewModel.individualRoute.getValue().getRouteItems()) {
                    if (identifier.equals(item.getIdentifier())) {
                        found = true;
                        result.add(new MapSelectableItem(item));
                        break;
                    }
                }
                if (!found) {
                    result.add(new MapSelectableItem(null, "Route " + identifier, "Route data missing", -1));
                }
            } else if (key.startsWith(UnifiedMapViewModel.WAYPOINT_KEY_PREFIX)) {
                final String fullGpxId = key.substring(UnifiedMapViewModel.WAYPOINT_KEY_PREFIX.length());
                final boolean found = viewModel.waypoints.readWithResult(wps -> {
                    for (Waypoint waypoint : wps) {
                        if (fullGpxId.equals(waypoint.getFullGpxId())) {
                            result.add(new MapSelectableItem(new RouteItem(waypoint)));
                            return true;
                        }
                    }
                    return false;
                });
                if (!found) {
                    result.add(new MapSelectableItem(null, "FluuGpxId " + fullGpxId, "Waypoint not found", -1));
                }
            } else if (key.startsWith(IndividualRouteLayer.KEY_INDIVIDUAL_ROUTE) && isLongTap) {
                result.add(new MapSelectableItem(viewModel.individualRoute.getValue()));
            } else if (key.startsWith(NavigationTargetLayer.KEY_TARGET_PATH) && isLongTap) {
                result.add(new MapSelectableItem(viewModel.navigationTargetRoute.getValue()));
            } else if (key.startsWith(TracksLayer.TRACK_KEY_PREFIX) && viewModel.getTracks().getTrack(key.substring(TracksLayer.TRACK_KEY_PREFIX.length())).getRoute() instanceof Route && isLongTap) {
                result.add(new MapSelectableItem((Route) viewModel.getTracks().getTrack(key.substring(TracksLayer.TRACK_KEY_PREFIX.length())).getRoute()));
            } else if (key.startsWith(WherigoLayer.WHERIGO_KEY_PRAEFIX) && !isLongTap) {
                result.add(new MapSelectableItem(WherigoGame.get().getZone(key.substring(WherigoLayer.WHERIGO_KEY_PRAEFIX.length())),
                        key.substring(WherigoLayer.WHERIGO_KEY_PRAEFIX.length()), // Zone name
                        WherigoGame.get().getCartridgeName(), // Wherigo
                        WherigoThingType.LOCATION.getIconId()));
            } else if (key.startsWith(GeoItemTestLayer.TESTLAYER_KEY_PREFIX)) {
                result.add(new MapSelectableItem(key, "Test item: " + key.substring(GeoItemTestLayer.TESTLAYER_KEY_PREFIX.length()), clickableItemsLayer.get(key).getType().toString(), -1));
            } else {
                missedKeys.add(key);
            }
        }
        Log.iForce(LOGPRAEFIX + "TOUCHED [" + touchedPoint + "/" + isLongTap + "] (identified " + result.size() + " of " + touchedKeys.size() + ", missed: " + missedKeys + ")");
        Log.d(LOGPRAEFIX + "TOUCHED DETAILS: " + result);

        if (result.isEmpty()) {
            if (isLongTap) {
                viewModel.longTapCoords.setValue(touchedPoint);
                if (viewModel.mapType.type == UMTT_SelectCoords) {
                    MapUtils.showSelectFromMapDialog(this, touchedPoint);
                } else {
                    MapUtils.createMapLongClickPopupMenu(this, touchedPoint, new Point(x, y), viewModel.individualRoute.getValue(), route -> viewModel.individualRoute.notifyDataChanged(), this::updateRouteTrackButtonVisibility, getCurrentTargetCache(), viewModel.mapType.fromList, viewModel::setTarget)
                            .setOnDismissListener(d -> viewModel.longTapCoords.setValue(null))
                            .show();
                }
            } else {
                if (sheetRemoveFragment()) {
                    return;
                }
                ActionBarUtils.toggleActionBar(this);
                GeoItemTestLayer.handleTapTest(clickableItemsLayer, this, touchedPoint, "", isLongTap);
            }
        } else if (result.size() == 1) {
            handleTap(result.get(0), touchedPoint, isLongTap, x, y);
        } else {
            try {
                final ArrayList<MapSelectableItem> sorted = new ArrayList<>(result);
                Collections.sort(sorted, MapSelectableItem.NAME_COMPARATOR);

                final SimpleDialog.ItemSelectModel<MapSelectableItem> model = new SimpleDialog.ItemSelectModel<>();
                model
                        .setItems(sorted)
                        .setDisplayViewMapper((item, itemGroup, ctx, view, parent) ->
                                        GeoItemSelectorUtils.createMapSelectableItemView(UnifiedMapActivity.this, item, GeoItemSelectorUtils.getOrCreateView(UnifiedMapActivity.this, view, parent)),
                                (item, itemGroup) -> item == null ? "" : item.getSortFilterString())
                        .setItemPadding(0);

                SimpleDialog.of(this).setTitle(R.string.map_select_multiple_items).selectSingle(model, item -> handleTap(item, touchedPoint, isLongTap, x, y));

            } catch (final Resources.NotFoundException e) {
                Log.e(LOGPRAEFIX + "showSelection", e);
            }
        }

    }

    private void handleTap(final MapSelectableItem item, final Geopoint touchedPoint, final boolean isLongTap, final int tapX, final int tapY) {
        final RouteItem routeItem = item.isRouteItem() ? item.getRouteItem() : null;
        if (isLongTap) {
            // toggle route item
            if (routeItem != null && Settings.isLongTapOnMapActivated()) {

                final Geocache cache = routeItem.getGeocache();

                if (Settings.isShowRouteMenu()) {
                    final SimplePopupMenu menu = MapUtils.createCacheWaypointLongClickPopupMenu(this, routeItem, tapX, tapY, viewModel.individualRoute.getValue(), viewModel, null);
                    if (MapStarUtils.canHaveStar(cache)) {
                        final String geocode = routeItem.getGeocode();
                        viewModel.cachesWithStarDrawn.write(cwsd -> {
                            final boolean isStarDrawn = cwsd.contains(geocode);
                            MapStarUtils.addMenuIfNecessary(menu, cache, isStarDrawn, drawStar -> {
                                CommonUtils.addRemove(cwsd, geocode, !drawStar);
                                viewModel.cachesWithStarDrawn.notifyDataChanged();
                            });
                        });
                    }
                    menu.show();
                } else {
                    viewModel.toggleRouteItem(this, routeItem);
                }
            } else if (item.isRoute() && routeTrackUtils != null && item.getRoute() != null) {
                // individual route or track
                if (lastElevationChartRoute != null && Strings.CS.equals(item.getRoute().getName(), lastElevationChartRoute)) {
                    elevationChartUtils.removeElevationChart();
                } else {
                    routeTrackUtils.showRouteTrackContextMenu(tapX, tapY, this::showElevationChart,
                            RouteTrackUtils.isIndividualRoute(item.getRoute()) ? viewModel.individualRoute.getValue() : item.getRoute(),
                            RouteTrackUtils.isNavigationTargetRoute(item.getRoute()) ? () -> viewModel.setTarget(null, null) : null);
                }
            }
        } else if (routeItem != null) {
            // open popup for element
            if (routeItem.getType() == RouteItem.RouteItemType.GEOCACHE) {
                viewModel.sheetInfo.setValue(new UnifiedMapViewModel.SheetInfo(routeItem.getGeocode(), 0));
                sheetShowDetails(viewModel.sheetInfo.getValue());
                MapMarkerUtils.addHighlighting(routeItem.getGeocache(), getResources(), nonClickableItemsLayer);
            } else if (routeItem.getType() == RouteItem.RouteItemType.WAYPOINT && routeItem.getWaypointId() != 0) {
                viewModel.sheetInfo.setValue(new UnifiedMapViewModel.SheetInfo(routeItem.getGeocode(), routeItem.getWaypointId()));
                sheetShowDetails(viewModel.sheetInfo.getValue());
                MapMarkerUtils.addHighlighting(routeItem.getWaypoint(), getResources(), nonClickableItemsLayer);
            }
        } else if (item.getData() instanceof Zone) {
            WherigoViewUtils.displayThing(this, item.getData(), false);
        } else if (item.getData() instanceof String) {
            GeoItemTestLayer.handleTapTest(clickableItemsLayer, this, touchedPoint, item.getData().toString(), isLongTap);
        } else if (item.getData() == null) {
            //error case
            SimpleDialog.of(this).setTitle(item.getName()).setMessage(item.getDescription()).show();
        }
    }

    private void hideElevationChart(final boolean alsoClearManualTarget) {
        elevationChartUtils.removeElevationChart();
        lastElevationChartRoute = null;

        if (alsoClearManualTarget) {
            viewModel.setTarget(null, null);
        }
    }

    private void showElevationChart(final Route item, final boolean forceShowElevationChart) {
        // elevation charts for individual route and/or routes/tracks
        if (elevationChartUtils == null) {
            elevationChartUtils = new ElevationChart(this, nonClickableItemsLayer);
        }
        if (forceShowElevationChart && lastElevationChartRoute != null) {
            hideElevationChart(false);
        }
        if (lastElevationChartRoute != null && Strings.CS.equals(item.getName(), lastElevationChartRoute)) {
            elevationChartUtils.removeElevationChart();
        } else {
            elevationChartUtils.showElevationChart(item, routeTrackUtils, () -> hideElevationChart(RouteTrackUtils.isNavigationTargetRoute(item)));
            lastElevationChartRoute = item.getName();
            if (RouteTrackUtils.isIndividualRoute(item)) {
                viewModel.individualRoute.observe(this, individualRoute -> {
                    if (lastElevationChartRoute != null && lastElevationChartRoute.isEmpty()) { // still individual route being shown?
                        elevationChartUtils.showElevationChart(individualRoute, routeTrackUtils, () -> hideElevationChart(false));
                    }
                });
            } else if (RouteTrackUtils.isNavigationTargetRoute(item)) {
                viewModel.navigationTargetRoute.observe(this, navigationTargetRoute -> {
                    if (lastElevationChartRoute != null && lastElevationChartRoute.equals(item.getName())) { // still navigation target route being shown?
                        elevationChartUtils.showElevationChart(navigationTargetRoute, routeTrackUtils, () -> hideElevationChart(true));
                    }
                });
            } else {
                viewModel.trackUpdater.observe(this, event -> {
                    if (viewModel.getTracks().getRoute(event.peek()) instanceof Route) {
                        final Route route = (Route) viewModel.getTracks().getRoute(event.peek());
                        if (route != null && Strings.CS.equals(lastElevationChartRoute, route.getName())) {
                            elevationChartUtils.showElevationChart(route, routeTrackUtils, () -> hideElevationChart(false));
                        }
                    }
                });
            }
        }
    }

    @Override
    protected void clearSheetInfo() {
        MapMarkerUtils.removeHighlighting(nonClickableItemsLayer);
        viewModel.sheetInfo.setValue(null);
    }

    // ========================================================================
    // distance checks for proximity notifications
    private static WaypointDistanceInfo getClosestDistanceInM(final Geopoint coord, final UnifiedMapViewModel viewModel) {
        WaypointDistanceInfo result;
        // work on a copy to avoid race conditions
        result = getClosestDistanceInM(coord, viewModel.caches.getListCopy(), Integer.MAX_VALUE, item -> ((Geocache) item).getShortGeocode() + " " + item.getName());
        result = getClosestDistanceInM(coord, viewModel.waypoints.getListCopy(), result.meters, item -> item.getName() + " (" + ((Waypoint) item).getWaypointType().gpx + ")");
        return result;
    }

    private static WaypointDistanceInfo getClosestDistanceInM(final Geopoint center, final List<? extends INamedGeoCoordinate> items, final int minDistanceOld, final Func1<INamedGeoCoordinate, String> getName) {
        int minDistance = minDistanceOld;
        String name = "";
        for (INamedGeoCoordinate item : items) {
            final Geopoint coords = item.getCoords();
            if (coords != null) {
                final int distance = (int) (1000f * coords.distanceTo(center));
                if (distance > 0 && distance < minDistance) {
                    minDistance = distance;
                    name = getName.call(item);
                }
            }
        }
        return new WaypointDistanceInfo(name, minDistance);
    }

    // ========================================================================
    // Lifecycle methods

    @Override
    protected void onSaveInstanceState(@NonNull final Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBundle(STATE_ROUTETRACKUTILS, routeTrackUtils.getState());
    }

    @Override
    protected void onStart() {
        super.onStart();

        // close outdated details popups & restart sheet (if required)
        sheetManageLifecycleOnStart(viewModel.sheetInfo.getValue(), sheetInfo -> viewModel.sheetInfo.setValue(sheetInfo));

        // resume location access
        resumeDisposables.add(geoDirUpdate.start(GeoDirHandler.UPDATE_GEODIR));
    }

    @Override
    protected void onStop() {
        this.resumeDisposables.clear();
        sheetManageLifecycleOnStop(viewModel);
        super.onStop();
    }

    @Override
    public void onPause() {
        if (mapFragment != null) {
            saveCenterAndZoom();
        }
        if (tileProvider != null) {
            tileProvider.onPause();
        }
        if (!Settings.isFeatureEnabledDefaultTrue(R.string.pref_useDelayedMapFragment)) {
            destroyMapFragment();
        }
        WherigoGame.get().removeListener(wherigoListenerId);
        super.onPause();
    }

    public void destroyMapFragment() {
        if (mapFragment != null) {
            getSupportFragmentManager().beginTransaction().remove(mapFragment).commitNowAllowingStateLoss();
        }
        mapFragment = null;
    }

    public static void acquireUnifiedMap(final UnifiedMapActivity newUnifiedMapActivity) {
        if (!Settings.isFeatureEnabledDefaultTrue(R.string.pref_useDelayedMapFragment)) {
            return;
        }
        final UnifiedMapActivity oldUnifiedMapActivity = unifiedMapActivity.get();
        if (oldUnifiedMapActivity != null) {
            // may be optimized further to only destroy map fragment if it's a VTM instance
            oldUnifiedMapActivity.destroyMapFragment();
        }
        unifiedMapActivity = new WeakReference<>(newUnifiedMapActivity);
    }

    @Override
    protected void onResume() {
        super.onResume();
        setAppIconAsUpIndicator(true);
        if (mapFragment == null) {
            recreate(); // restart with a fresh MapView
            return; // prevent further execution on the old activity instance
        }

        // (re)attach wherigo zones to the map currently in foreground (there may be several maps in activity stack)
        WherigoLayer.get().setLayer(clickableItemsLayer);

        reloadCachesAndWaypoints();
        MapUtils.updateFilterBar(this, viewModel.mapType.filterContext);

        if (Settings.removeFromRouteOnLog()) {
            viewModel.reloadIndividualRoute();
        }

        if (tileProvider != null) {
            tileProvider.onResume();
        }

        // remove a listener possibly left over from a previous onResume() (no-op if none was registered yet)
        WherigoGame.get().removeListener(wherigoListenerId);
        wherigoListenerId = WherigoGame.get().addListener(nt -> {
            final View view = findViewById(R.id.container_wherigo);
            if (view != null) {
                view.setVisibility(WherigoGame.get().isPlaying() ? View.VISIBLE : GONE);
            }
        });
    }

    private void openWherigoPopup() {
        final Dialog dialog = WherigoViewUtils.getQuickViewDialog(this);
        dialog.show();
    }

    @Override
    protected void onDestroy() {
        // static WherigoLayer singleton must not keep a reference to this activity's layer (and thus its MapView)
        WherigoLayer.get().releaseLayer(clickableItemsLayer);
        if (navigationTargetLayer != null) {
            navigationTargetLayer.destroy();
        }
        if (tileProvider != null) {
            tileProvider.onDestroy();
        }
        super.onDestroy();
    }

    private void initializeLongClicks() {
        new Handler().post(() -> {
            final View mapViewSelect = findViewById(R.id.menu_select_mapview);
            if (mapViewSelect != null) {
                mapViewSelect.setOnLongClickListener(v -> {
                    final AbstractTileProvider localTileProvider = Settings.getPreviousTileProvider();
                    Settings.setPreviousTileProvider(tileProvider);
                    changeMapSource(localTileProvider);
                    return true;
                });
            }

            final View liveButton = findViewById(R.id.menu_map_live);
            if (liveButton != null) {
                liveButton.setOnLongClickListener(v -> {
                    viewModel.mapType = UnifiedMapType.getPlainMapWithTarget(viewModel.mapType); // switch to PLAIN mode
                    viewModel.transientIsLiveEnabled.setValue(false);
                    Settings.setLiveMap(false);
                    reloadCachesAndWaypoints();
                    return true;
                });
            }
        });
    }
}
