package cgeo.geocaching;

import cgeo.geocaching.network.Cookies;
import cgeo.geocaching.settings.Settings;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.notifications.NotificationChannels;
import cgeo.geocaching.utils.AndroidRxUtils;
import cgeo.geocaching.utils.CgeoUncaughtExceptionHandler;
import cgeo.geocaching.utils.ContextLogger;
import cgeo.geocaching.utils.Log;
import cgeo.geocaching.utils.MessageCenterUtils;
import cgeo.geocaching.utils.ProcessUtils;
import cgeo.geocaching.utils.TransactionSizeLogger;
import cgeo.geocaching.utils.offlinetranslate.TranslateAccessor;
import cgeo.geocaching.utils.offlinetranslate.TranslationModelManager;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.UserManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import io.reactivex.rxjava3.exceptions.UndeliverableException;
import io.reactivex.rxjava3.plugins.RxJavaPlugins;
import org.oscim.backend.CanvasAdapter;

public class CgeoApplication extends Application {

    private static CgeoApplication instance;
    private final AtomicInteger lowPrioNotificationCounter = new AtomicInteger(0);
    private final AtomicBoolean hasHighPrioNotification = new AtomicBoolean(false);

    private Context localeContext;

    private final LifecycleInfo lifecycleInfo;

    // STARTUP instrumentation: captured when the Application class is loaded by the
    // Android process — i.e. the earliest moment we can observe in user code.
    public static final long startupNanos = System.nanoTime();

    public static long elapsedStartupMs() {
        return (System.nanoTime() - startupNanos) / 1_000_000L;
    }

    public static String elapsedMsSinceStartup() {
        return "[▷" + elapsedStartupMs() + "ms]";
    }
    private static class LifecycleInfo implements ActivityLifecycleCallbacks {

        private Activity currentForegroundActivity = null;
        private final List<Runnable> lifecycleListeners = new ArrayList<>();

        @Override
        public void onActivityCreated(@NonNull final Activity activity, @Nullable final Bundle savedInstanceState) {
            //do nothing
        }

        @Override
        public void onActivityStarted(@NonNull final Activity activity) {
            //do nothing
        }

        @Override
        public void onActivityResumed(@NonNull final Activity activity) {
            if (currentForegroundActivity != activity) {
                currentForegroundActivity = activity;
                callListeners();
            }
        }

        @Override
        public void onActivityPaused(@NonNull final Activity activity) {
            if (activity == currentForegroundActivity) {
                currentForegroundActivity = null;
                callListeners();
            }
        }

        @Override
        public void onActivityStopped(@NonNull final Activity activity) {
            //do nothing
        }

        @Override
        public void onActivitySaveInstanceState(@NonNull final Activity activity, @NonNull final Bundle outState) {
            //do nothing
        }

        @Override
        public void onActivityDestroyed(@NonNull final Activity activity) {
            //do nothing
        }

        private void callListeners() {
            for (Runnable r : lifecycleListeners) {
                r.run();
            }
        }
    }



    public CgeoApplication() {
        instance = this;
        this.lifecycleInfo = new LifecycleInfo();
        try {
            registerActivityLifecycleCallbacks(this.lifecycleInfo);
        } catch (Exception ex) {
            Log.e("Exception", ex);
        }
    }

    public static CgeoApplication getInstance() {
        return instance;
    }

    public Activity getCurrentForegroundActivity() {
        return lifecycleInfo.currentForegroundActivity;
    }

    public void addLifecycleListener(final Runnable run) {
        this.lifecycleInfo.lifecycleListeners.add(run);
    }

    @Override
    public void onCreate() {
        Log.iForce("---------------- CGeoApplication: startup -------------");
        Log.e("c:geo version " + BuildConfig.VERSION_NAME);
        try (ContextLogger ignore = new ContextLogger(true, "CGeoApplication.onCreate")) {
            super.onCreate();

            // distinguish between c:geo main process and subprocesses (eg: brouter_service), that don't need full initialization
            final boolean isMainProcess = ProcessUtils.isMainProcess(this);

            TransactionSizeLogger.get().setRequested();

            // error handlers
            CgeoUncaughtExceptionHandler.installUncaughtExceptionHandler(this);
            setupRxJavaErrorHandler();

            Settings.setAppThemeAutomatically(this);

            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.O) {
                fixUserManagerMemoryLeak();
            }

            if (isMainProcess) {
                initApplicationLocale();

                // initialize cgeo notification channels
                NotificationChannels.createNotificationChannels(this);

                // ensure initialization of lists
                DataStore.getLists();

                // Restore cookies
                Cookies.restoreCookies();

                // dump hash key to log, if requested
                // Log.e("app hashkey: " + getApplicationHashkey(this));

                MessageCenterUtils.configureMessageCenterPolling();
            }

            LooperLogger.startLogging(Looper.getMainLooper());

            if (isMainProcess) {
                applyVTMScales();

                //initialize TranslationModelManager
                TranslationModelManager.get().initialize();

                // building list of tileproviders is costly, it includes file system reads
                // + validity check for offline map files, thus preload list in background
                AndroidRxUtils.computationScheduler.scheduleDirect(Settings::getTileProvider);
            }
        }
    }

    private void setupRxJavaErrorHandler() {
        RxJavaPlugins.setErrorHandler(throwable -> {
            Throwable cause = throwable;

            // Unwraps the exception if it is wrapped in an UndeliverableException
            if (throwable instanceof UndeliverableException) {
                cause = throwable.getCause();
            }

            // Handle specific known cases
            if (cause instanceof IOException || cause instanceof InterruptedException || cause instanceof java.util.concurrent.RejectedExecutionException) {
                // Fine: network/file disruption, some blocking code was cancelled, or Scheduler/ThreadPool was shut down before the stream finished
            } else if (cause instanceof NullPointerException || cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
                // That's likely a bug in the application or in RxJava
                Objects.requireNonNull(Thread.currentThread().getUncaughtExceptionHandler()).uncaughtException(Thread.currentThread(), cause);
            } else {
                // Log remaining unknown errors
                Log.e("RxJava Global Error: " + (cause == null ? "(unknown cause)" : cause.getMessage()));
            }
        });
    }

    private void applyVTMScales() {
        CanvasAdapter.userScale = Settings.getInt(R.string.pref_vtmUserScale, 100) / 100.0f;
        CanvasAdapter.textScale = Settings.getInt(R.string.pref_vtmTextScale, 100) / 100f;
        CanvasAdapter.symbolScale = Settings.getInt(R.string.pref_vtmSymbolScale, 100) / 100f;
    }

    /**
     * <a href="https://code.google.com/p/android/issues/detail?id=173789">...</a>
     * introduced with JELLY_BEAN_MR2 / fixed in October 2016
     */
    private void fixUserManagerMemoryLeak() {
        try {
            // invoke UserManager.get() via reflection
            final Method m = UserManager.class.getMethod("get", Context.class);
            m.setAccessible(true);
            m.invoke(null, this);
        } catch (final Throwable e) {
            if (BuildConfig.DEBUG) {
                throw new IllegalStateException("Cannot fix UserManager memory leak", e);
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull final Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        initApplicationLocale();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE);
    }

    /**
     * Since Android 14 apps no longer get notified about TRIM_MEMORY_MODERATE and TRIM_MEMORY_COMPLETE, but only about
     * <ul>
     * <li>TRIM_MEMORY_UI_HIDDEN: happens on every switch to another app, so nothing is released here</li>
     * <li>TRIM_MEMORY_BACKGROUND: process may be killed to free memory</li>
     * <li>TRIM_MEMORY_RUNNING_CRITICAL (since Android 17): app has reached its memory limit and may be killed any time</li>
     * </ul>
     * As those happen in regular usage as well, only data that can be restored is released for them
     * (caches stored in the database, translation models).
     */
    @SuppressWarnings("deprecation") // TRIM_MEMORY_MODERATE is still being used by Android 13 and below
    @Override
    public void onTrimMemory(final int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_MODERATE) {
            Log.i("Cleaning applications cache to trim memory");
            DataStore.removeAllFromCache();
        } else if (level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_RUNNING_CRITICAL) {
            final int removed = DataStore.removeCachesInDatabaseFromCache();
            Log.i("Trim memory (level " + level + "): removed " + removed + " caches from memory");
        }
        if (level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_RUNNING_CRITICAL) {
            TranslateAccessor.get().releaseModels();
        }
    }

    /**
     * Enforce a specific language if the user decided so.
     */
    public void initApplicationLocale() {
        final Locale locale = Settings.getApplicationLocale();
        // Set default locale for Java-side formatting (String.format, toLowerCase, etc.)
        Locale.setDefault(locale);
        // Create a locale-aware context for Android resource lookups (getString, etc.)
        final Configuration config = new Configuration(getResources().getConfiguration());
        config.setLocale(locale);
        localeContext = createConfigurationContext(config);
    }

    /**
     * Returns a Context configured with the user-selected application locale.
     * Use this context for string resource lookups instead of getApplicationContext().
     */
    @NonNull
    public Context getLocaleContext() {
        if (localeContext == null) {
            initApplicationLocale();
        }
        return localeContext;
    }

    public AtomicInteger getLowPrioNotificationCounter() {
        return lowPrioNotificationCounter;
    }

    public AtomicBoolean getHasHighPrioNotification() {
        return hasHighPrioNotification;
    }


    // retrieve fingerprint with getKeyHash(context)
    @SuppressWarnings("unused")
    @SuppressLint("PackageManagerGetSignatures")
    private static String getApplicationHashkey(final Context context) {
        final char[] hexChars = "0123456789ABCDEF".toCharArray();
        final StringBuilder sb = new StringBuilder();
        try {
            final PackageInfo info;
            info = context.getPackageManager().getPackageInfo(BuildConfig.APPLICATION_ID, PackageManager.GET_SIGNATURES);
            for (Signature signature : info.signatures) {
                final MessageDigest md = MessageDigest.getInstance("SHA");
                md.update(signature.toByteArray());
                for (byte c : md.digest()) {
                    sb.append(hexChars[Byte.toUnsignedInt(c) / 16]).append(hexChars[c & 15]).append(' ');
                }
            }
        } catch (Exception e) {
            return e.toString();
        }
        return sb.toString();
    }
}
