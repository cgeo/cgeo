package cgeo.geocaching.unifiedmap.layers;

import cgeo.geocaching.R;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.FileUtils;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.Log;

import android.content.Context;
import android.database.sqlite.SQLiteException;

import java.io.File;
import java.util.ArrayList;

import org.apache.commons.lang3.Strings;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.mbtiles.MBTilesFile;
import org.mapsforge.map.android.mbtiles.TileMBTilesLayer;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.layer.Layer;
import org.mapsforge.map.layer.cache.InMemoryTileCache;
import org.mapsforge.map.view.MapView;
import org.oscim.android.tiling.source.mbtiles.MBTilesBitmapTileSource;
import org.oscim.layers.tile.bitmap.BitmapTileLayer;
import org.oscim.map.Map;

public class MBTilesLayerHelper {

    /** size of tile cache in relation to the maximum number of tiles being visible at the same time */
    private static final float CACHE_SIZE_FACTOR = 5 / 3f;

    private MBTilesLayerHelper() {
        //no instance
    }

    /** returns a list of BitmapTileLayers for all .mbtiles used for background maps (VTM variant) */
    public static ArrayList<BitmapTileLayer> getBitmapTileLayersVTM(final Context context, final Map map) {
        final ArrayList<BitmapTileLayer> result = new ArrayList<>();
        final File[] files = getMBTilesSources(context);
        if (files != null) {
            for (File file : files) {
                final MBTilesBitmapTileSource tilesFile;
                try {
                    tilesFile = new MBTilesBitmapTileSource(file.getAbsolutePath(), 192, null);
                    result.add(new BitmapTileLayer(map, tilesFile));
                } catch (SQLiteException e) {
                    showAndLogError(context, file, e);
                }
            }
        }
        return result;
    }

    /** returns a list of BitmapTileLayers for all .mbtiles used for background maps (Mapsforge variant) */
    public static ArrayList<TileMBTilesLayer> getBitmapTileLayersMapsforge(final Context context, final MapView mapView) {
        final ArrayList<TileMBTilesLayer> result = new ArrayList<>();
        final File[] files = getMBTilesSources(context);
        if (files != null) {
            for (File file : files) {
                final TileMBTilesLayer tilesFile;
                try {
                    tilesFile = new TileMBTilesLayer(new InMemoryTileCache(getTileCacheSize(context, mapView)), mapView.getModel().mapViewPosition, true, new MBTilesFile(file), AndroidGraphicFactory.INSTANCE);
                    result.add(tilesFile);
                } catch (SQLiteException e) {
                    showAndLogError(context, file, e);
                }
            }
        }
        return result;
    }

    /** adapts the cache size of all background map layers, to be called after the tile size has changed (Mapsforge variant) */
    public static void updateTileCacheSizesMapsforge(final Context context, final MapView mapView) {
        final int cacheSize = getTileCacheSize(context, mapView);
        for (Layer layer : mapView.getLayerManager().getLayers()) {
            if (layer instanceof TileMBTilesLayer) {
                ((InMemoryTileCache) ((TileMBTilesLayer) layer).getTileCache()).setCapacity(cacheSize);
            }
        }
    }

    /**
     * Calculates the maximum number of tiles being visible at the same time for the current tile size, plus some reserve.
     * The cache must not be smaller, as visible tiles would supersede each other and be reloaded endlessly.
     * The reserve avoids reloading when moving back some screens, as background maps are often used to cover large distances.
     * But it should not be much larger either, as every tile may need more than 2 MB on high density displays.
     */
    private static int getTileCacheSize(final Context context, final MapView mapView) {
        // area to be covered by tiles is largest if map is rotated by 45 degrees
        final double overdrawFactor = mapView.getModel().frameBufferModel.getOverdrawFactor() * Math.sqrt(2);
        return AndroidUtil.getMinimumCacheSize(context, mapView.getModel().displayModel.getTileSize(), overdrawFactor, CACHE_SIZE_FACTOR);
    }

    private static void showAndLogError(final Context context, final File file, final Exception e) {
        SimpleDialog.ofContext(context)
                .setTitle(TextParam.text(LocalizationUtils.getString(R.string.error_opening_backgroundmap)))
                .setMessage(TextParam.text("'" + file.getAbsolutePath() + "'\r\n\r\n" + e.getMessage()))
                .show(null);
        Log.e("Error opening background map: '" + file.getAbsolutePath() + "': " + e.getMessage());
    }

    /** returns a list of .mbtiles files found in app-specific media folder, typically /Android/media/(app-id)/*.mbtiles */
    private static File[] getMBTilesSources(final Context context) {
        return context.getExternalMediaDirs()[0].listFiles((dir, name) -> Strings.CS.endsWith(name, FileUtils.BACKGROUND_MAP_FILE_EXTENSION));
    }
}
