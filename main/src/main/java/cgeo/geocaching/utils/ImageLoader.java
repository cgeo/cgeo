package cgeo.geocaching.utils;

import cgeo.geocaching.network.HtmlImage;
import cgeo.geocaching.utils.functions.Action1;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.observers.DisposableObserver;

/** Helper class to retrieve image data and cache it in-memory. Handles local and remote image uris */
public class ImageLoader {

    private static final AtomicLong QUALITY_VERSION = new AtomicLong();
    private long qualityVersion = QUALITY_VERSION.get();
    private String htmlImageCode;

    /** Invalidate reduced images retained by other loaders after an original has been downloaded. */
    public static void invalidateQualityCaches() {
        QUALITY_VERSION.incrementAndGet();
    }

    private final Object imageCacheMutex = new Object();
    private final LeastRecentlyUsedMap<String, HtmlImage.ImageData> imageCache;
    private final Map<String, List<Action1<HtmlImage.ImageData>>> imageCacheListeners = new HashMap<>();
    private final CompositeDisposable imageCacheDisposable = new CompositeDisposable();

    public ImageLoader() {
        this(2);
    }

    public ImageLoader(final int cacheSize) {
        this.htmlImageCode = HtmlImage.SHARED;
        this.imageCache = new LeastRecentlyUsedMap.LruCache<>(cacheSize);
    }

    /** set the code BEFORE starting to use the imageloader */
    public void setCode(final String htmlImageCode) {
        if (Objects.equals(htmlImageCode, this.htmlImageCode)) {
            return;
        }
        this.clear();
        this.htmlImageCode = htmlImageCode == null ? HtmlImage.SHARED : htmlImageCode;
    }

    public void loadImage(final String imageUrl, final Action1<HtmlImage.ImageData> action) {
        loadImage(imageUrl, action, null);
    }

    public void loadImage(final String imageUrl, final Action1<HtmlImage.ImageData> action, final Runnable actionOnCacheMiss) {
        loadImage(imageUrl, action, actionOnCacheMiss, false);
    }

    public void loadOriginalImage(final String imageUrl, final Action1<HtmlImage.ImageData> action) {
        synchronized (imageCacheMutex) {
            // Recheck disk even if an earlier upgrade was cached in memory and has since been deleted.
            imageCache.remove("original:" + imageUrl);
        }
        loadImage(imageUrl, action, null, true);
    }

    private void loadImage(final String imageUrl, final Action1<HtmlImage.ImageData> action, final Runnable actionOnCacheMiss, final boolean original) {
        final long requestQualityVersion = QUALITY_VERSION.get();
        final String cacheKey = (original ? "original:" : "preferred:" + requestQualityVersion + ":") + imageUrl;
        synchronized (imageCacheMutex) {
            if (!original && qualityVersion != requestQualityVersion) {
                imageCache.clear();
                qualityVersion = requestQualityVersion;
            }
            if (imageCache.containsKey(cacheKey)) {
                action.call(imageCache.get(cacheKey));
                return;
            }
            if (actionOnCacheMiss != null) {
                actionOnCacheMiss.run();
            }
            if (imageCacheListeners.containsKey(cacheKey)) {
                imageCacheListeners.get(cacheKey).add(action);
                return;
            }

            imageCacheListeners.put(cacheKey, new ArrayList<>(Collections.singletonList(action)));
            final HtmlImage imgGetter = new HtmlImage(this.htmlImageCode, true, false, false);
            imgGetter.setLoadMetadata(true);

            final DisposableObserver<HtmlImage.ImageData> observer = new DisposableObserver<HtmlImage.ImageData>() {
                @Override
                public void onNext(final HtmlImage.ImageData imgData) {
                    synchronized (imageCacheMutex) {
                        if (original || requestQualityVersion == QUALITY_VERSION.get()) {
                            imageCache.put(cacheKey, imgData);
                        }
                        if (imageCacheListeners.containsKey(cacheKey)) {
                            for (Action1<HtmlImage.ImageData> a : imageCacheListeners.get(cacheKey)) {
                                a.call(imgData);
                            }
                        }
                        imageCacheListeners.remove(cacheKey);
                    }
                }

                private void notifyOriginalFailure() {
                    synchronized (imageCacheMutex) {
                        final List<Action1<HtmlImage.ImageData>> listeners = imageCacheListeners.remove(cacheKey);
                        if (original && listeners != null) {
                            for (final Action1<HtmlImage.ImageData> listener : listeners) {
                                listener.call(HtmlImage.IMAGE_ERROR_DATA);
                            }
                        }
                    }
                }

                @Override
                public void onError(final Throwable e) {
                    Log.w("ImageLoader: could not load " + imageUrl, e);
                    notifyOriginalFailure();
                    removeFromContainer();
                }

                @Override
                public void onComplete() {
                    notifyOriginalFailure();
                    removeFromContainer();
                }

                /** a terminated subscription has to leave the container, it would otherwise grow with every loaded image */
                private void removeFromContainer() {
                    imageCacheDisposable.delete(this);
                }
            };
            // add before subscribing: the observer may terminate on the main thread while we are still here
            imageCacheDisposable.add(observer);
            imgGetter.fetchDrawableWithMetadata(imageUrl, original).observeOn(AndroidSchedulers.mainThread()).subscribe(observer);
        }
    }

    public void clear() {
        synchronized (imageCacheMutex) {
            imageCache.clear();
            imageCacheListeners.clear();
            imageCacheDisposable.clear();
        }
    }


}
