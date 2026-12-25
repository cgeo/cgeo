package cgeo.geocaching.maps;

import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.export.IndividualRouteExport;
import cgeo.geocaching.files.GPXIndividualRouteImporter;
import cgeo.geocaching.files.GPXTrackOrRouteImporter;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.Viewport;
import cgeo.geocaching.maps.routing.RouteOptimizationHelper;
import cgeo.geocaching.maps.routing.RouteSortActivity;
import cgeo.geocaching.models.IndividualRoute;
import cgeo.geocaching.models.NavigationTargetRoute;
import cgeo.geocaching.models.Route;
import cgeo.geocaching.models.RouteItem;
import cgeo.geocaching.models.RouteSegment;
import cgeo.geocaching.models.geoitem.IGeoItemSupplier;
import cgeo.geocaching.service.CacheDownloaderService;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.ContentStorageActivityHelper;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.storage.PersistableFolder;
import cgeo.geocaching.storage.extension.Trackfiles;
import cgeo.geocaching.ui.ColorPickerUI;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.ui.dialog.SimplePopupMenu;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.MenuUtils;
import cgeo.geocaching.utils.UriUtils;
import cgeo.geocaching.utils.functions.Action2;
import cgeo.geocaching.utils.functions.Func0;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.apache.commons.lang3.StringUtils;
import org.mapsforge.map.android.hills.DemFolderAndroidContent;
import org.mapsforge.map.elevation.ElevationAPI;
import org.mapsforge.map.layer.hills.DemFolder;

public class RouteTrackUtils {

    private static final int REQUEST_SORT_INDIVIDUAL_ROUTE = 4712;
    private static final String STATE_CSAH = "rtu_csah";

    private final Activity activity;
    private final ContentStorageActivityHelper csah;
    private View popup = null;
    private Tracks tracks = null;
    private BottomSheetDialog dialog = null;
    // elevation chart action belonging to the currently open popup - kept here as the track list gets rebuilt from several places
    private Action2<Route, Boolean> popupShowElevationChart = null;
    // number of track imports/reloads still running; the dialog's track list gets rebuilt once all of them have finished
    private final AtomicInteger pendingTrackLoads = new AtomicInteger(0);

    private final Runnable reloadIndividualRoute;
    private final Runnable clearIndividualRoute;

    private final Tracks.UpdateTrack updateTrack;
    private final Route.CenterOnPosition centerOnPosition;

    private final Func0<Boolean> isTargetSet;

    public RouteTrackUtils(final Activity activity, final Bundle savedState, final Route.CenterOnPosition centerOnPosition, final Runnable clearIndividualRoute, final Runnable reloadIndividualRoute, final Tracks.UpdateTrack updateTrack, final Func0<Boolean> isTargetSet) {
        Log.d("[RouteTrackDebug] RouteTrackUtils initialized");
        this.activity = activity;
        this.centerOnPosition = centerOnPosition;
        this.clearIndividualRoute = clearIndividualRoute;
        this.reloadIndividualRoute = reloadIndividualRoute;
        this.updateTrack = updateTrack;
        this.isTargetSet = isTargetSet;

        this.csah = new ContentStorageActivityHelper(activity, savedState == null ? null : savedState.getBundle(STATE_CSAH))
                .addSelectActionCallback(ContentStorageActivityHelper.SelectAction.SELECT_FILE, Uri.class, this::importIndividualRoute)
                .addSelectActionCallback(ContentStorageActivityHelper.SelectAction.SELECT_FILE_MULTIPLE, List.class, this::importTracks);
    }

    private void importIndividualRoute(final Uri uri) {
        if (uri != null) {
            Log.d("[RouteTrackDebug] Start import of individual route");
            GPXIndividualRouteImporter.doImport(activity, uri);
            reloadIndividualRoute.run();
        }
    }

    private void importTracks(final List<Uri> uris) {
        if (uris != null && this.updateTrack != null) {
            for (Uri uri : uris) {
                Log.d("[RouteTrackDebug] Start import of track " + uri);
                pendingTrackLoads.incrementAndGet();
                GPXTrackOrRouteImporter.doImport(activity, uri, UriUtils.getLastPathSegment(uri), (route) -> {
                    Log.d("[RouteTrackDebug] Finished import of track " + uri + ": " + (route == null ? "null returned" : "updating map"));
                    try {
                        if (route != null) {
                            final String key = tracks.add(activity, uri, route instanceof Route ? ((Route) route).getName() : null, updateTrack);
                            tracks.setRoute(key, route);
                            updateTrack.updateRoute(key, route, tracks.getColor(key), tracks.getWidth(key));
                        }
                    } finally {
                        onTrackLoadFinished();
                    }
                });
            }
        }
    }

    public void setTracks(final Tracks tracks) {
        this.tracks = tracks;
    }

    /**
     * Shows a popup menu for individual route related items
     */
    public void showPopup(final IndividualRoute individualRoute, final Action2<Geopoint, String> setTarget, @Nullable final Action2<Route, Boolean> showElevationChart) {
        popup = activity.getLayoutInflater().inflate(R.layout.routes_tracks_dialog, null);
        popupShowElevationChart = showElevationChart;
        updateDialogIndividualRoute(popup, individualRoute, setTarget, showElevationChart);
        updateDialogTracks(popup, tracks);
        dialog = Dialogs.bottomSheetDialogWithActionbar(activity, popup, R.string.routes_tracks_dialog_title);
        dialog.setOnDismissListener(dialog1 -> {
            popup = null;
            popupShowElevationChart = null;
        });
        dialog.show();
    }

    // ---------------------------------------------------------------------------------------------
    // route/track context menu-related methods

    /** show a popup for track/individual route, opened by using a long-tap on that item on the map */
    public void showRouteTrackContextMenu(final int tapX, final int tapY, final Action2<Route, Boolean> handleLongTapOnRoutesOrTracks, final Route route, final Runnable onDelete) {
        final SimplePopupMenu menu = SimplePopupMenu.of(activity).setMenuContent(R.menu.map_routetrack_context).setPosition(new Point(tapX, tapY), 0);
        menu.setOnCreatePopupMenuListener(menu1 -> configureContextMenu(menu1, handleLongTapOnRoutesOrTracks != null, route, true));
        menu.setOnItemClickListener(item -> handleContextMenuClick(item, null, handleLongTapOnRoutesOrTracks, route, onDelete)); // popup closes on click, so no menu to update
        menu.show();
    }

    public static void configureContextMenu(final Menu menu, final boolean showElevationChart, final IGeoItemSupplier route, final boolean hidePerDefault) {
        configureContextMenu(menu, showElevationChart, route, hidePerDefault, route != null, route != null && route.isHidden());
    }

    /**
     * variant to be used for tracks, which may not be loaded into memory (as their display is switched off) - route is null for those
     *
     * @param itemExists whether there is an item behind this menu at all (true for a track which is not loaded into memory)
     * @param isHidden   current visibility state of that item
     */
    public static void configureContextMenu(final Menu menu, final boolean showElevationChart, @Nullable final IGeoItemSupplier route, final boolean hidePerDefault, final boolean itemExists, final boolean isHidden) {
        MenuUtils.enableIconsInOverflowMenu(menu);

        final boolean isIndividualRoute = isIndividualRoute(route);
        final boolean isNavigationTargetRoute = isNavigationTargetRoute(route);
        configureMenuItem(menu.findItem(R.id.menu_showElevationChart), showElevationChart, null);
        configureMenuItem(menu.findItem(R.id.menu_edit), isIndividualRoute, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.menu_color), !isIndividualRoute && !isNavigationTargetRoute, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.menu_rename), !isIndividualRoute && !isNavigationTargetRoute, null);
        configureMenuItem(menu.findItem(R.id.menu_center), true, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.menu_optimize), isIndividualRoute, null);
        configureMenuItem(menu.findItem(R.id.menu_refresh), isIndividualRoute, null);
        configureMenuItem(menu.findItem(R.id.menu_invert_order), isIndividualRoute, null);
        configureMenuItem(menu.findItem(R.id.menu_visibility), itemExists && !isNavigationTargetRoute, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.menu_delete), !isNavigationTargetRoute, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.menu_clear_target), isNavigationTargetRoute, hidePerDefault);
        configureMenuItem(menu.findItem(R.id.indivroute_export_route), isIndividualRoute, null);
        configureMenuItem(menu.findItem(R.id.indivroute_export_track), isIndividualRoute, null);
        configureMenuItem(menu.findItem(R.id.indivroute_load), isIndividualRoute, null);
        configureVisibility(menu.findItem(R.id.menu_visibility), isHidden);
        configureDataDependentMenuItems(menu, route);
    }

    /**
     * enables/disables those menu items which need the item's data to be loaded into memory,
     * which is not the case for a track whose display is switched off
     */
    private static void configureDataDependentMenuItems(@Nullable final Menu menu, @Nullable final IGeoItemSupplier route) {
        if (menu == null) {
            return;
        }
        MenuUtils.setEnabledWithIcon(menu.findItem(R.id.menu_showElevationChart), route instanceof Route);
        MenuUtils.setEnabledWithIcon(menu.findItem(R.id.menu_center), route != null);
    }

    @SuppressLint("AlwaysShowAction")
    private static void configureMenuItem(final MenuItem item, final boolean visible, final Boolean hidePerDefault) {
        item.setVisible(visible);
        if (hidePerDefault != null) {
            item.setShowAsAction(hidePerDefault ? MenuItem.SHOW_AS_ACTION_NEVER : MenuItem.SHOW_AS_ACTION_ALWAYS);
        }
    }

    private static void configureVisibility(final MenuItem item, final boolean isHidden) {
        item.setIcon(isHidden ? R.drawable.visibility_off : R.drawable.visibility);
        item.setTitle(LocalizationUtils.getString(isHidden ? R.string.make_visible : R.string.hide));
    }

    /** returns the key of the track supplying the given route, or null if that route does not belong to a track */
    @Nullable
    public String getTrackKey(@Nullable final IGeoItemSupplier route) {
        return tracks == null ? null : tracks.findKey(route);
    }

    public boolean handleContextMenuClick(final MenuItem item, @Nullable final Menu menu, final Action2<Route, Boolean> showElevationChart, final IGeoItemSupplier route, @Nullable final Runnable onDelete) {
        return handleContextMenuClick(item, menu, showElevationChart, getTrackKey(route), route, onDelete);
    }

    /**
     * variant to be used for tracks, which may not be loaded into memory (as their display is switched off), so they need
     * to be identified by their key. The given route is ignored for those, as it may have been released in the meantime.
     *
     * @param menu menu the clicked item belongs to, used to update the enabled state of its items - may be null for menus closing on click
     */
    public boolean handleContextMenuClick(final MenuItem item, @Nullable final Menu menu, final Action2<Route, Boolean> showElevationChart, @Nullable final String trackKey, @Nullable final IGeoItemSupplier givenRoute, @Nullable final Runnable onDelete) {
        final IGeoItemSupplier route = trackKey == null ? givenRoute : tracks.getRoute(trackKey);
        final int id = item.getItemId();
        if (id == R.id.menu_showElevationChart && showElevationChart != null && route instanceof Route) {
            if (dialog != null) {
                dialog.dismiss();
            }
            showElevationChart.call((Route) route, true);
        } else if (id == R.id.menu_edit && isIndividualRoute(route)) {
            activity.startActivityForResult(new Intent(activity, RouteSortActivity.class), REQUEST_SORT_INDIVIDUAL_ROUTE);
        } else if (id == R.id.menu_optimize && isIndividualRoute(route)) {
            final RouteOptimizationHelper roh = new RouteOptimizationHelper(((IndividualRoute) route).getRouteItems());
            roh.start(activity, this::storeAndReloadIndividualRoute);
        } else if (id == R.id.menu_invert_order && isIndividualRoute(route)) {
            final ArrayList<RouteItem> newRouteItems = new ArrayList<>(((IndividualRoute) route).getRouteItems());
            Collections.reverse(newRouteItems);
            storeAndReloadIndividualRoute(newRouteItems);
        } else if (id == R.id.menu_color && trackKey != null) {
            setTrackColor(activity, tracks, trackKey, item, updateTrack);
        } else if (id == R.id.menu_rename && trackKey != null) {
            SimpleDialog.ofContext(activity)
                    .setTitle(TextParam.text(LocalizationUtils.getString(R.string.routes_tracks_change_name)))
                    .input(new SimpleDialog.InputOptions().setInitialValue(tracks.getDisplayname(trackKey)), newName -> {
                        if (StringUtils.isNotBlank(newName)) {
                            tracks.setDisplayname(trackKey, newName);
                            updateDialogTracks(popup, tracks);
                        }
                    });
        } else if (id == R.id.menu_visibility) {
            final boolean willBeHidden = trackKey != null ? !tracks.isHidden(trackKey) : !route.isHidden();
            if (trackKey != null) {
                tracks.hide(trackKey, willBeHidden);
                if (willBeHidden) {
                    // remove from map and release the parsed data from memory
                    updateTrack.updateRoute(trackKey, null, tracks.getColor(trackKey), tracks.getWidth(trackKey));
                    configureDataDependentMenuItems(menu, null);
                } else {
                    // while being hidden the track was not kept in memory, so load & parse it now
                    reloadTrack(tracks.getTrackfile(trackKey), updateTrack, () -> configureDataDependentMenuItems(menu, tracks.getRoute(trackKey)));
                }
            } else {
                route.setHidden(willBeHidden);
                if (isIndividualRoute(route)) {
                    reloadIndividualRoute.run();
                }
            }
            configureVisibility(item, willBeHidden);
        } else if (id == R.id.menu_center && route != null) {
            if (route instanceof Route) {
                ((Route) route).setCenter(centerOnPosition);
            } else {
                final Viewport vp = route.getViewport();
                centerOnPosition.centerOnPosition(vp.getCenter().getLatitude(), vp.getCenter().getLongitude(), vp);
            }
        } else if (id == R.id.menu_delete) {
            if (isIndividualRoute(route)) {
                SimpleDialog.of(activity).setTitle(R.string.map_clear_individual_route).setMessage(R.string.map_clear_individual_route_confirm).confirm(() -> {
                    clearIndividualRoute.run();
                    if (onDelete != null) {
                        onDelete.run();
                    }
                });
            } else if (trackKey != null) {
                SimpleDialog.of(activity).setTitle(R.string.map_clear_track).setMessage(TextParam.text(LocalizationUtils.getString(R.string.map_clear_track_confirm, tracks.getDisplayname(trackKey)))).confirm(() -> {
                    tracks.remove(trackKey);
                    updateTrack.updateRoute(trackKey, null, tracks.getColor(trackKey), tracks.getWidth(trackKey));
                    if (onDelete != null) {
                        onDelete.run();
                    }
                });
            }
        } else if (id == R.id.menu_clear_target) {
            if (onDelete != null) {
                onDelete.run();
            }
        } else if (id == R.id.menu_refresh && isIndividualRoute(route)) {
            // create list of geocodes contained in individual route (including geocodes for contained waypoints)
            final Set<String> geocodes = new HashSet<>();
            final RouteSegment[] segments = ((Route) route).getSegments();
            for (RouteSegment segment : segments) {
                if (segment != null) {
                    final RouteItem routeItem = segment.getItem();
                    if (routeItem != null) {
                        final String geocode = routeItem.getGeocode();
                        if (StringUtils.isNotBlank(geocode)) {
                            geocodes.add(geocode);
                        }
                    }
                }
            }
            // refresh those caches
            CacheDownloaderService.downloadCaches(activity, geocodes, true, true, null);
        } else if (id == R.id.indivroute_export_route && isIndividualRoute(route)) {
            new IndividualRouteExport(activity, (Route) route, false);
        } else if (id == R.id.indivroute_export_track && isIndividualRoute(route)) {
            new IndividualRouteExport(activity, (Route) route, true);
        } else if (id == R.id.indivroute_load && isIndividualRoute(route)) {
                if (((Route) route).getNumSegments() == 0) {
                    startFileSelectorIndividualRoute();
                } else {
                    SimpleDialog.of(activity).setTitle(R.string.map_load_from_GPX).setMessage(R.string.map_load_individual_route_confirm).confirm(this::startFileSelectorIndividualRoute);
                }
        } else {
            return false;
        }
        return true;
    }

    private void storeAndReloadIndividualRoute(final ArrayList<RouteItem>newRouteItems) {
        AndroidRxUtils.andThenOnUi(Schedulers.io(), () -> DataStore.saveIndividualRoute(newRouteItems), reloadIndividualRoute);
    }

    // ---------------------------------------------------------------------------------------------
    // route/track bottom menu-related methods

    private void startFileSelectorIndividualRoute() {
        csah.selectFile(null, PersistableFolder.GPX.getUri());
    }

    private void updateDialogIndividualRoute(final View dialog, final IndividualRoute individualRoute, final Action2<Geopoint, String> setTarget, @Nullable final Action2<Route, Boolean> showElevationChart) {
        if (dialog == null) {
            return;
        }
        final boolean hasIndividualRoute = isRouteNonEmpty(individualRoute);
        dialog.findViewById(R.id.indivroute).setVisibility(hasIndividualRoute ? View.VISIBLE : View.GONE);
        final View v1 = dialog.findViewById(R.id.indivroute_block);
        v1.setVisibility(hasIndividualRoute ? View.GONE : View.VISIBLE);
        final View v2 = dialog.findViewById(R.id.indivroute_load);
        v2.setOnClickListener(hasIndividualRoute ? null : (view) -> {
            startFileSelectorIndividualRoute();
            this.dialog.dismiss();
        });

        if (hasIndividualRoute) {
            final Toolbar tb = dialog.findViewById(R.id.routes_track_item);
            if (tb.getMenu() == null || tb.getMenu().size() == 0) {
                tb.inflateMenu(R.menu.map_routetrack_context);
            }
            tb.setOnMenuItemClickListener(item -> handleContextMenuClick(item, tb.getMenu(), showElevationChart, individualRoute, () -> updateDialogIndividualRoute(dialog, individualRoute, setTarget, showElevationChart)));
            final Menu menu = tb.getMenu();
            configureContextMenu(menu, true, individualRoute, false);

            final CheckBox vAutoTarget = dialog.findViewById(R.id.auto_target);
            vAutoTarget.setChecked(Settings.isAutotargetIndividualRoute());
            vAutoTarget.setOnClickListener(v3 -> {
                setAutotargetIndividualRoute(activity, individualRoute, !Settings.isAutotargetIndividualRoute());
                updateDialogClearTargets(popup, individualRoute, setTarget, showElevationChart);
            });
        }
        updateDialogClearTargets(dialog, individualRoute, setTarget, showElevationChart);
    }

    private void updateDialogTracks(final View dialog, final Tracks tracks) {
        if (dialog == null) {
            return;
        }
        final LinearLayout tracklist = dialog.findViewById(R.id.tracklist);
        tracklist.removeAllViews();
        dialog.findViewById(R.id.trackroute_load).setOnClickListener(v1 -> csah.selectMultipleFiles(null, PersistableFolder.GPX.getUri()));

        if (tracks != null) {
            // traverse all tracks, including those currently not loaded into memory (as their display is switched off)
            tracks.traverseAll((key, geoData) -> {
                final Toolbar tb = activity.getLayoutInflater().inflate(R.layout.routes_tracks_item, null).findViewById(R.id.routes_track_item);
                tb.inflateMenu(R.menu.map_routetrack_context);
                // the route is deliberately not passed on: it is resolved from the key on click, as it may have been released from memory in the meantime
                tb.setOnMenuItemClickListener(item -> handleContextMenuClick(item, tb.getMenu(), popupShowElevationChart, key, null, () -> updateDialogTracks(dialog, tracks)));
                configureContextMenu(tb.getMenu(), true, geoData, false, true, tracks.isHidden(key));

                final TextView displayName = tb.findViewById(R.id.item_title);
                displayName.setText(tracks.getDisplayname(key));

                final MenuItem vColor = tb.getMenu().findItem(R.id.menu_color);
                setColorIcon(vColor, tracks.getColor(key));
                vColor.getActionView().setOnClickListener(view -> setTrackColor(activity, tracks, key, vColor, updateTrack));

                tracklist.addView(tb);
            });
        }
    }

    private static void setTrackColor(final Activity activity, final Tracks tracks, final String key, final MenuItem item, final Tracks.UpdateTrack updateTrack) {
        new ColorPickerUI(activity, tracks.getColor(key), tracks.getWidth(key), false, 0, 0, true, true).show((newColor, newWidth) -> {
            tracks.setColor(key, newColor);
            tracks.setWidth(key, newWidth);
            setColorIcon(item, newColor);
            updateTrack.updateRoute(key, tracks.getRoute(key), tracks.getColor(key), tracks.getWidth(key));
        });
    }

    private static void setColorIcon(@NonNull final MenuItem item, final int newColor) {
        final Drawable d = ColorPickerUI.getViewImage(null, newColor, false);
        d.mutate().setColorFilter(null);
        final ImageButton v = ((ImageButton) item.getActionView());
        v.setBackground(d);
        v.setMinimumHeight(ViewUtils.dpToPixel(36));
        v.setMinimumWidth(ViewUtils.dpToPixel(36));
    }

    private void updateDialogClearTargets(final View dialog, final IndividualRoute individualRoute, final Action2<Geopoint, String> setTarget, final Action2<Route, Boolean> showElevationChart) {
        final View vClearTargets = dialog.findViewById(R.id.clear_targets);
        vClearTargets.setVisibility(isTargetSet.call() || Settings.isAutotargetIndividualRoute() ? View.VISIBLE : View.GONE);
        vClearTargets.setOnClickListener(v1 -> {
            if (setTarget != null) {
                setTarget.call(null, null);
            }
            Settings.setAutotargetIndividualRoute(false);
            individualRoute.triggerTargetUpdate(true);
            ActivityMixin.showToast(activity, R.string.map_manual_targets_cleared);
            updateDialogIndividualRoute(dialog, individualRoute, setTarget, showElevationChart);
        });
    }

    private boolean isRouteNonEmpty(final IGeoItemSupplier route) {
        return route != null && (!(route instanceof Route) || ((Route) route).getNumSegments() > 0);
    }

    public void reloadTrack(@Nullable final Trackfiles trackfile, final Tracks.UpdateTrack updateTrack) {
        reloadTrack(trackfile, updateTrack, null);
    }

    /** @param onFinished run after loading has finished (successfully or not) */
    public void reloadTrack(@Nullable final Trackfiles trackfile, final Tracks.UpdateTrack updateTrack, @Nullable final Runnable onFinished) {
        if (trackfile == null) {
            return;
        }
        final Uri uri = Trackfiles.getUriFromKey(trackfile.getKey());
        Log.d("[RouteTrackDebug] Start reloading track from trackfile " + trackfile.getFilename());
        pendingTrackLoads.incrementAndGet();
        GPXTrackOrRouteImporter.doImport(activity, uri, trackfile.getDisplayname(), (route) -> {
            try {
                if (route != null) {
                    Log.d("[RouteTrackDebug] Reloading track from trackfile " + trackfile.getFilename() + " finished, updating map");
                    route.setHidden(trackfile.isHidden());
                    // publish the route first, so that the dialog is rebuilt with the track being known as loaded
                    updateTrack.updateRoute(trackfile.getKey(), route, trackfile.getColor(), trackfile.getWidth());
                } else {
                    Log.d("[RouteTrackDebug] Reloading track from trackfile " + trackfile.getFilename() + " returned null");
                }
            } finally {
                onTrackLoadFinished();
            }
            if (onFinished != null) {
                onFinished.run();
            }
        });
    }

    /** rebuilds the dialog's track list once the last pending track import/reload has finished */
    private void onTrackLoadFinished() {
        if (pendingTrackLoads.decrementAndGet() <= 0) {
            pendingTrackLoads.set(0);
            updateDialogTracks(popup, tracks);
        }
    }

    public void updateRouteTrackButtonVisibility(final View button, final IndividualRoute route) {
        updateRouteTrackButtonVisibility(button, route, tracks);
    }

    public void updateRouteTrackButtonVisibility(final View button, final IndividualRoute route, final Tracks tracks) {
        final AtomicBoolean someTrackAvailable = new AtomicBoolean(isRouteNonEmpty(route) || isTargetSet.call());
        if (tracks != null) {
            // tracks currently not loaded into memory (r == null) need to be counted as well,
            // otherwise the user would have no way to switch their display on again
            tracks.traverseAll((key, r) -> {
                if (!someTrackAvailable.get() && (r == null || isRouteNonEmpty(r))) {
                    someTrackAvailable.set(true);
                }
            });
        }
        button.setVisibility(someTrackAvailable.get() ? View.VISIBLE : View.GONE);
    }

    public boolean onActivityResult(final int requestCode, final int resultCode, final Intent data) {
        if (csah.onActivityResult(requestCode, resultCode, data)) {
            return true;
        }
        if (requestCode == REQUEST_SORT_INDIVIDUAL_ROUTE) {
            reloadIndividualRoute.run();
            return true;
        }
        return (csah.onActivityResult(requestCode, resultCode, data));
    }

    public Bundle getState() {
        final Bundle bundle = new Bundle();
        bundle.putBundle(STATE_CSAH, this.csah.getState());
        return bundle;
    }

    public static void setAutotargetIndividualRoute(final Activity activity, final IndividualRoute route, final boolean newValue) {
        Settings.setAutotargetIndividualRoute(newValue);
        route.triggerTargetUpdate(!Settings.isAutotargetIndividualRoute());
        ActivityMixin.invalidateOptionsMenu(activity);
    }

    public static boolean isIndividualRoute(final IGeoItemSupplier route) {
        return route instanceof IndividualRoute;
    }

    public static boolean isNavigationTargetRoute(final IGeoItemSupplier route) {
        return route instanceof NavigationTargetRoute;
    }

    /**
     * Adds missing elevation data (tracks only)
     */
    public static void addMissingElevationData(final Route route) {
        if (!route.isRouteable()) {
            final RouteSegment[] segments = route.getSegments();
            for (RouteSegment segment : segments) {
                if (null == segment.getElevation() || segment.getElevation().size() != segment.getSize()) {
                    final ArrayList<Float> newElevation = getElevation(segment.getPoints());
                    if (newElevation != null && !newElevation.isEmpty()) {
                        segment.setElevation(newElevation);
                    }
                }
            }
        }
    }

    /**
     * Retrieves elevation data for given list of points
     * <br />
     * Uses fast elevation data retrieval from Mapsforge's hillshading routines - requires
     * hillshading data to be downloaded first, but is independent of current map type
     */
    @Nullable
    public static ArrayList<Float> getElevation(@NonNull final ArrayList<Geopoint> points) {
        if (points.isEmpty()) {
            return null;
        }

        final List<double[]> tempIn = new ArrayList<>();
        for (Geopoint geo : points) {
            tempIn.add(new double[]{ geo.getLatitude(), geo.getLongitude()});
        }

        final Context context = CgeoApplication.getInstance();
        final DemFolder shadingFolder = new DemFolderAndroidContent(PersistableFolder.OFFLINE_MAP_SHADING.getUri(), context, context.getContentResolver());
        final double[] tempOut = new double[points.size()];
        new ElevationAPI(shadingFolder).getElevation(tempIn, tempOut);

        final ArrayList<Float> result = new ArrayList<>(tempOut.length);
        for (double d : tempOut) {
            result.add((float) d);
        }
        return result;
    }

}
