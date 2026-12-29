package cgeo.geocaching.unifiedmap.mapsforge;

import cgeo.geocaching.CgeoApplication;
import cgeo.geocaching.R;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.location.Viewport;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.ui.dialog.Dialogs;
import cgeo.geocaching.unifiedmap.AbstractMapFragment;
import cgeo.geocaching.unifiedmap.UnifiedMapActivity;
import cgeo.geocaching.unifiedmap.geoitemlayer.IProviderGeoItemLayer;
import cgeo.geocaching.unifiedmap.geoitemlayer.MapsforgeV6GeoItemLayer;
import cgeo.geocaching.unifiedmap.layers.MBTilesLayerHelper;
import cgeo.geocaching.unifiedmap.overlays.TileOverlayLayerHelper;
import cgeo.geocaching.unifiedmap.tileproviders.AbstractMapsforgeOnlineTileProvider;
import cgeo.geocaching.unifiedmap.tileproviders.AbstractMapsforgeTileProvider;
import cgeo.geocaching.unifiedmap.tileproviders.AbstractTileProvider;
import cgeo.geocaching.utils.AngleUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;

import android.app.Activity;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.text.HtmlCompat;
import androidx.core.util.Pair;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.mapsforge.core.graphics.Canvas;
import org.mapsforge.core.model.Dimension;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.Point;
import org.mapsforge.core.model.Rotation;
import org.mapsforge.core.util.LatLongUtils;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.core.util.Parameters;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.mbtiles.TileMBTilesLayer;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.Layer;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.download.TileDownloadLayer;
import org.mapsforge.map.model.Model;
import org.mapsforge.map.model.common.Observer;
import org.mapsforge.map.view.InputListener;
import org.oscim.core.BoundingBox;

public class MapsforgeFragment extends AbstractMapFragment implements Observer {

    private volatile MapView mMapView;
    private TileCache tileCache;
    private MapsforgeThemeHelper themeHelper;
    private View mapAttribution;
    private boolean doReapplyTheme = false;
    private MapEventsReceiver mapEventsReceiver = null;
    private final List<TileDownloadLayer> overlayLayers = new ArrayList<>();
    private final Map<String, TileCache> overlayCaches = new HashMap<>();

    public MapsforgeFragment() {
        super(R.layout.unifiedmap_mapsforge_fragment);
        AndroidGraphicFactory.createInstance(CgeoApplication.getInstance());
    }

    @Override
    public void onViewCreated(final @NonNull View view, final @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // set some parameters for Mapsforge library
        // Support for multi-threaded map painting
        Parameters.NUMBER_OF_THREADS = Settings.getMapOsmThreads();
        // Use fast parent tile rendering to increase performance when zooming in
        Parameters.PARENT_TILES_RENDERING = Parameters.ParentTilesRendering.SPEED;

        mMapView = requireView().findViewById(R.id.mapViewMapsforge);
        // the render theme reads its colours through this callback, so it has to be in place
        // before any theme is parsed - which happens once the tile layer is added below
        mMapView.getModel().displayModel.setThemeCallback(Settings.getMapGrayscale() ? new GrayscaleThemeCallback() : null);
        setMapRotation(Settings.getMapRotation());
        mapAttribution = requireView().findViewById(R.id.map_attribution);

        // create tile cache (taking driving mode into account when calculating tile cache size)
        setDrivingMode(true);
        // use own tile cache implementation to avoid blocking UI thread when purging (e.g. on destroy)
        tileCache = BackgroundPurgingFileSystemTileCache.createTileCache(requireContext(), "mapcache", mMapView.getModel().displayModel.getTileSize(), 2f, mMapView.getModel().frameBufferModel.getOverdrawFactor());
        setDrivingMode(false);

        themeHelper = new MapsforgeThemeHelper(requireActivity(), this::updateBackgroundMapCacheSizes);

        if (position != null) {
            setCenter(position);
        }
        setZoom(zoomLevel);

        mMapView.addInputListener(new InputListener() {
            @Override
            public void onMoveEvent() {
                if (Boolean.TRUE.equals(viewModel.followMyLocation.getValue())) {
                    viewModel.followMyLocation.setValue(false);
                }
            }

            @Override
            public void onZoomEvent() {

            }
        });

        if (onMapReadyTasks != null) {
            onMapReadyTasks.run();
        }
    }

    @Override
    public void onChange() {
        repaintRotationIndicator(getCurrentBearing());
        ((UnifiedMapActivity) requireActivity()).notifyZoomLevel(getCurrentZoom());
    }

    private void startMap() {
        if (mMapView == null) {
            return;
        }
        mMapView.getMapScaleBar().setVisible(true);
        mMapView.getMapScaleBar().setDistanceUnitAdapter(mMapView.getMapScaleBar().getDistanceUnitAdapter());
        mMapView.setBuiltInZoomControls(false);
        mMapView.setZoomLevelMax((byte) currentTileProvider.getZoomMax());

        //make room for map attribution icon button
        final int mapAttPx = Math.round(this.getResources().getDisplayMetrics().density * 30);
        mMapView.getMapScaleBar().setMarginHorizontal(mapAttPx);

        if (Settings.getMapBackgroundMapLayer() && currentTileProvider.supportsBackgroundMaps()) {
            for (TileMBTilesLayer backgroundMap : MBTilesLayerHelper.getBitmapTileLayersMapsforge(requireActivity(), mMapView)) {
                mMapView.getLayerManager().getLayers().add(backgroundMap);
            }
        }
        addTileOverlays();

        if (this.mapAttribution != null) {
            this.mapAttribution.setOnClickListener(v -> displayMapAttribution());
        }
    }

    private void displayMapAttribution() {
        final Pair<String, Boolean> mapAttribution = currentTileProvider.getMapAttribution();
        if (mapAttribution == null || StringUtils.isBlank(mapAttribution.first)) {
            return;
        }

        //create text message
        CharSequence message = HtmlCompat.fromHtml(mapAttribution.first, HtmlCompat.FROM_HTML_MODE_LEGACY);
        if (mapAttribution.second) {
            final SpannableString s = new SpannableString(message);
            ViewUtils.safeAddLinks(s, Linkify.ALL);
            message = s;
        }

        final AlertDialog alertDialog = Dialogs.newBuilder(getContext())
                .setTitle(LocalizationUtils.getString(R.string.map_source_attribution_dialog_title))
                .setCancelable(true)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, pos) -> dialog.dismiss())
                .create();
        alertDialog.show();

        // Make the URLs in TextView clickable. Must be called after show()
        // Note: we do NOT use the "setView()" option of AlertDialog because this screws up the layout
        ((TextView) alertDialog.findViewById(android.R.id.message)).setMovementMethod(LinkMovementMethod.getInstance());
    }


    // ========================================================================
    // lifecycle methods

    @Override
    public void onStart() {
        super.onStart();
        initLayers();
        if (doReapplyTheme) {
            applyTheme(); // @todo: There must be a less resource-intensive way of applying style-changes...
            doReapplyTheme = false;
        }
        if (mapEventsReceiver == null && mMapView != null) {
            mapEventsReceiver = new MapEventsReceiver();
            mMapView.getLayerManager().getLayers().add(mapEventsReceiver);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // mMapView.onResume();
        if (mMapView != null) {
            mMapView.getModel().mapViewPosition.addObserver(this);
            if (currentTileProvider instanceof AbstractMapsforgeOnlineTileProvider) {
                ((AbstractMapsforgeOnlineTileProvider) currentTileProvider).addTileLayer(this, mMapView);
            }
        }
        addTileOverlays();
    }

    @Override
    public void onPause() {
        // mMapView.onPause();
        removeTileOverlays();
        if (mMapView != null) {
            if (currentTileProvider instanceof AbstractMapsforgeOnlineTileProvider) {
                ((AbstractMapsforgeOnlineTileProvider) currentTileProvider).removeTileLayer(mMapView);
            }
            mMapView.getModel().mapViewPosition.removeObserver(this);
        }
        super.onPause();
    }

    /**
     * (Re-)creates the layers for the enabled tile overlays. Existing ones are removed first, as
     * this is called both on tile source changes and on resume and layers must not stack up.
     */
    private void addTileOverlays() {
        removeTileOverlays();
        for (TileDownloadLayer overlay : TileOverlayLayerHelper.getTileLayersMapsforge(requireContext(), mMapView, overlayCaches)) {
            // appended, so that overlays end up above the base map, which is inserted at index 0
            mMapView.getLayerManager().getLayers().add(overlay);
            overlay.onResume();
            overlayLayers.add(overlay);
        }
    }

    /** Tear down the overlay layers but keep their caches, mirroring AbstractMapsforgeTileProvider.removeTileLayer */
    private void removeTileOverlays() {
        for (TileDownloadLayer overlay : overlayLayers) {
            overlay.onPause();
            mMapView.getLayerManager().getLayers().remove(overlay);
            overlay.onDestroy(); // without this the layer's JobQueue keeps holding mapViewPosition
        }
        overlayLayers.clear();
    }

    private void destroyTileOverlayCaches() {
        for (TileCache cache : overlayCaches.values()) {
            cache.destroy();
        }
        overlayCaches.clear();
    }

    @Override
    public void onDestroyView() {
        // call super first to stop the background viewport updater before tearing down the map view
        super.onDestroyView();
//        themeHelper.disposeTheme();
        removeTileOverlays();
        destroyTileOverlayCaches();
        mapEventsReceiver = null;
        final MapView mapView = mMapView;
        if (mapView != null) {
            mMapView = null;
            mapView.destroyAll();
        }
    }


    // ========================================================================
    // tilesource handling

    public TileCache getTileCache() {
        return tileCache;
    }

    @Override
    public boolean supportsTileSource(final AbstractTileProvider newSource) {
        return newSource instanceof AbstractMapsforgeTileProvider;
    }

    @Override
    public void prepareForTileSourceChange() {
        if (currentTileProvider != null && mMapView != null) {
            ((AbstractMapsforgeTileProvider) currentTileProvider).prepareForTileSourceChange(mMapView);
        }
        super.prepareForTileSourceChange();
    }

    @Override
    public boolean setTileSource(final AbstractTileProvider newSource, final boolean force) {
        final boolean needsUpdate = super.setTileSource(newSource, force);
        if (needsUpdate && mMapView != null) {
            ((AbstractMapsforgeTileProvider) currentTileProvider).addTileLayer(this, mMapView);
            startMap();
        }
        return needsUpdate;
    }


    // ========================================================================
    // layer handling

    @Override
    public IProviderGeoItemLayer<?> createGeoItemProviderLayer() {
        return mMapView != null ? new MapsforgeV6GeoItemLayer(mMapView) : null;
    }


    // ========================================================================
    // position related methods

    @Override
    public void setCenter(final Geopoint geopoint) {
        this.position = geopoint;
        if (mMapView == null) {
            return;
        }
        try {
            mMapView.setCenter(new LatLong(geopoint.getLatitude(), geopoint.getLongitude()));
        } catch (IllegalArgumentException e) {
            Log.e("MapsforgeFragment.setCenter: Invalid geopoint (lat=" + geopoint.getLatitude() + ", lon=" + geopoint.getLongitude() + ")\n" + Arrays.toString(e.getStackTrace()));
            ViewUtils.showShortToast(getActivity(), R.string.err_center_coordinates_invalid);
            mMapView.setCenter(new LatLong(41.89018, 12.49237)); // Use Rome, Colosseo as visual indicator for error case
        }
    }

    @Override
    public Geopoint getCenter() {
        if (mMapView == null) {
            return position != null ? position : new Geopoint(0.0d, 0.0d);
        }
        final LatLong pos = mMapView.getModel().mapViewPosition.getMapPosition().latLong;
        return new Geopoint(pos.getLatitude(), pos.getLongitude());
    }

    @Override
    public Viewport getViewport() {
        // getViewport() is called from a background thread (ViewportUpdater), while mMapView may be reset
        // concurrently in onDestroyView() => work on a local copy to avoid NPEs
        final MapView mapView = mMapView;
        if (mapView == null) {
            return null;
        }
        final Model model = mapView.getModel();
        if (model == null) {
            return null;
        }
        final LatLong center = model.mapViewPosition.getCenter();
        return new Viewport(new Geopoint(center.latitude, center.longitude), getLatitudeSpan(mapView, model), getLongitudeSpan(mapView, model));
    }

    private static double getLatitudeSpan(@NonNull final MapView mapView, @NonNull final Model model) {
        double span = 0;
        final long mapSize = MercatorProjection.getMapSize(model.mapViewPosition.getZoomLevel(), model.displayModel.getTileSize());
        final Point center = MercatorProjection.getPixelAbsolute(model.mapViewPosition.getCenter(), mapSize);

        final int height = mapView.getHeight();
        if (height > 0) {
            try {
                final LatLong low = mercatorFromPixels(center.x, center.y - height / 2.0, mapSize);
                final LatLong high = mercatorFromPixels(center.x, center.y + height / 2.0, mapSize);
                span = Math.abs(high.latitude - low.latitude);
            } catch (final IllegalArgumentException ex) {
                //should never happen due to handling in "mercatorFromPixels", but leave it here just in case
                Log.w("Exception when calculating latitude span (center:" + center + ", h/w:" + mapView.getDimension(), ex);
            }
        }
        return span;
    }

    private static double getLongitudeSpan(@NonNull final MapView mapView, @NonNull final Model model) {
        double span = 0;
        final long mapSize = MercatorProjection.getMapSize(model.mapViewPosition.getZoomLevel(), model.displayModel.getTileSize());
        final Point center = MercatorProjection.getPixelAbsolute(model.mapViewPosition.getCenter(), mapSize);

        final int width = mapView.getWidth();
        if (width > 0) {
            try {
                final LatLong low = mercatorFromPixels(center.x - width / 2.0, center.y, mapSize);
                final LatLong high = mercatorFromPixels(center.x + width / 2.0, center.y, mapSize);
                span = Math.abs(high.longitude - low.longitude);
            } catch (final IllegalArgumentException ex) {
                //should never happen due to handling in "mercatorFromPixels", but leave it here just in case
                Log.w("Exception when calculating longitude span (center:" + center + ", h/w:" + mapView.getDimension(), ex);
            }
        }
        return span;
    }

    /**
     * Calculates projection of pixel to coord.
     * For this method to operate normally, it should 0 <= pixelX <= maxSize and 0 <= pixelY <= mapSize
     * <br>
     * If either pixelX or pixelY is OUT of these bounds, it is assumed that the map displays the WHOLE WORLD
     * (and this displayed whole world map is smaller than the device's display size of the map.)
     * In these cases, lat/lon is projected to the world-border-coordinates (for lat: -85° - 85°, for lon: -180° - 180°)
     */
    private static LatLong mercatorFromPixels(final double pixelX, final double pixelY, final long mapSize) {
        final double normedPixelX = toBounds(pixelX, 0, mapSize);
        final double normedPixelY = toBounds(pixelY, 0, mapSize);
        final LatLong ll = MercatorProjection.fromPixels(normedPixelX, normedPixelY, mapSize);
        final double lon = toBounds(ll.longitude, -180, 180);
        final double lat = toBounds(ll.latitude, -85, 85);
        return new LatLong(lat, lon);
    }

    private static double toBounds(final double value, final double min, final double max) {
        return value < min ? min : Math.min(value, max);
    }

    @Override
    public void setDrivingMode(final boolean enabled) {
        if (mMapView == null) {
            return;
        }
        mMapView.setMapViewCenterY(enabled ? 0.75f : 0.5f);
        mMapView.getModel().frameBufferModel.setOverdrawFactor(Math.max(mMapView.getModel().frameBufferModel.getOverdrawFactor(), mMapView.getMapViewCenterY() * 2));
    }


    // ========================================================================
    // zoom, bearing & heading methods

    @Override
    public void zoomToBounds(final Viewport bounds) {
        zoomToBounds(new BoundingBox(bounds.bottomLeft.getLatitudeE6(), bounds.bottomLeft.getLongitudeE6(), bounds.topRight.getLatitudeE6(), bounds.topRight.getLongitudeE6()));
    }

    public void zoomToBounds(final BoundingBox bounds) {
        if (mMapView == null) {
            return;
        }
        if (bounds.getLatitudeSpan() == 0 && bounds.getLongitudeSpan() == 0) {
            setCenter(new Geopoint(bounds.getCenterPoint().getLatitude(), bounds.getCenterPoint().getLongitude()));
        } else {
            // add some margin to not cut-off items at the edge
            // Google Maps does this implicitly, so we need to add it here map-specific
            final BoundingBox extendedBounds = bounds.extendMargin(1.1f);
            if (mMapView.getWidth() == 0 || mMapView.getHeight() == 0) {
                //See Bug #14948: w/o map width/height the bounds can't be calculated
                // -> postpone animation to later on UI thread (where map width/height will be set)
                mMapView.post(() -> zoomToBoundsDirect(extendedBounds));
            } else {
                zoomToBoundsDirect(extendedBounds);
            }
        }
    }

    private void zoomToBoundsDirect(final BoundingBox bounds) {
        if (mMapView == null) {
            return;
        }
        setCenter(new Geopoint(bounds.getCenterPoint().getLatitude(), bounds.getCenterPoint().getLongitude()));
        final int tileSize = mMapView.getModel().displayModel.getTileSize();
        final byte newZoom = LatLongUtils.zoomForBounds(new Dimension(mMapView.getWidth(), mMapView.getHeight()),
                new org.mapsforge.core.model.BoundingBox(bounds.getMinLatitude(), bounds.getMinLongitude(), bounds.getMaxLatitude(), bounds.getMaxLongitude()), tileSize);
        setZoom(newZoom);
    }

    @Override
    public int getCurrentZoom() {
        if (mMapView == null) {
            return zoomLevel;
        }
        return mMapView.getModel().mapViewPosition.getZoomLevel();
    }

    @Override
    public void setZoom(final int zoomLevel) {
        this.zoomLevel = zoomLevel;
        if (mMapView != null) {
            mMapView.setZoomLevel((byte) Math.max(Math.min(zoomLevel, getZoomMax()), getZoomMin()));
        }
    }

    @Override
    public void zoomInOut(final boolean zoomIn) {
        if (mMapView == null) {
            return;
        }
        if (zoomIn) {
            mMapView.getModel().mapViewPosition.zoomIn();
        } else {
            mMapView.getModel().mapViewPosition.zoomOut();
        }
    }

    @Override
    public void setMapRotation(final int mapRotation) {
        super.setMapRotation(mapRotation);
        if (mMapView != null) {
            mMapView.getTouchGestureHandler().setRotationEnabled(mapRotation == Settings.MAPROTATION_MANUAL);
        }
    }

    @Override
    public float getCurrentBearing() {
        if (mMapView == null) {
            return 0.0f;
        }
        return AngleUtils.normalize(360 - mMapView.getMapRotation().degrees); // Mapsforge uses opposite way of calculating bearing compared to GM
    }

    @Override
    public void setBearing(final float bearing) {
        if (mMapView == null) {
            return;
        }
        final float adjustedBearing = AngleUtils.normalize(360 - bearing); // Mapsforge uses opposite way of calculating bearing compared to GM
        mMapView.rotate(new Rotation(adjustedBearing, mMapView.getWidth() * 0.5f, mMapView.getHeight() * 0.5f));
        mMapView.getLayerManager().redrawLayers();
    }


    // ========================================================================
    // theme & language related methods

    @Override
    public void selectTheme(final Activity activity) {
        themeHelper.selectMapTheme(((AbstractMapsforgeTileProvider) currentTileProvider).getTileLayer(), tileCache);
    }

    @Override
    public void selectThemeOptions(final Activity activity) {
        themeHelper.selectMapThemeOptions();
        doReapplyTheme = true;
    }

    @Override
    public void applyTheme() {
        themeHelper.reapplyMapTheme(((AbstractMapsforgeTileProvider) currentTileProvider).getTileLayer(), tileCache);
    }

    private void updateBackgroundMapCacheSizes() {
        if (mMapView != null) {
            MBTilesLayerHelper.updateTileCacheSizesMapsforge(mMapView.getContext(), mMapView);
        }
    }

    @Override
    public void setPreferredLanguage(final String language) {
        currentTileProvider.setPreferredLanguage(language);
        requireActivity().recreate();
    }


    // ========================================================================
    // additional menu entries


    // ========================================================================
    // Tap handling methods

    class MapEventsReceiver extends Layer {

        @Override
        public boolean onLongPress(final LatLong tapLatLong, final Point layerXY, final Point tapXY) {
            if (mMapView == null) {
                return false;
            }
            final int[] location = new int[2];
            mMapView.getLocationOnScreen(location);
            onTapCallback(tapLatLong.getLatitudeE6(), tapLatLong.getLongitudeE6(), (int) tapXY.x + location[0], (int) tapXY.y + location[1], true);
            return true;
        }

        @Override
        public boolean onTap(final LatLong tapLatLong, final Point layerXY, final Point tapXY) {
            if (mMapView == null) {
                return false;
            }
            final int[] location = new int[2];
            mMapView.getLocationOnScreen(location);
            onTapCallback(tapLatLong.getLatitudeE6(), tapLatLong.getLongitudeE6(), (int) tapXY.x + location[0], (int) tapXY.y + location[1], false);
            return true;
        }

        @Override
        public void draw(final org.mapsforge.core.model.BoundingBox boundingBox, final byte zoomLevel, final Canvas canvas, final Point topLeftPoint, final Rotation rotation) {
            // nothing to do
        }
    }

}
