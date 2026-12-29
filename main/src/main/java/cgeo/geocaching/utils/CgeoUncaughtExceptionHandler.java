package cgeo.geocaching.utils;

import cgeo.geocaching.CrashActivity;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.Thread.UncaughtExceptionHandler;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;

import io.reactivex.rxjava3.exceptions.CompositeException;
import org.apache.commons.lang3.Strings;

public final class CgeoUncaughtExceptionHandler {

    /** common package prefix of all c:geo classes (class names are not obfuscated in release builds) */
    private static final String CGEO_PACKAGE_PREFIX = "cgeo.";

    private CgeoUncaughtExceptionHandler() {
        // utility class
    }

    public static void installUncaughtExceptionHandler(final Context context) {
        final UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            // OkHttp threads can be interrupted when a request cancellation occurs, this should
            // be ignored.
            if (Strings.CS.startsWith(thread.getName(), "OkHttp ")) {
                return;
            }

            //ALWAYS log uncaught exceptions
            Log.w("UncaughtException", ex);

            // If debug is enabled, check more advanced stuff
            if (Log.isDebug()) {
                Throwable exx = ex;
                while (exx.getCause() != null) {
                    exx = exx.getCause();
                }
                if (exx.getClass().equals(OutOfMemoryError.class)) {
                    // writing to the storage root needs a permission we no longer have (scoped
                    // storage), so put the dump into the log files folder instead
                    try {
                        Log.w("OutOfMemory");
                        final Uri dumpFileUri = DebugUtils.writeMemoryDump();
                        Log.w("Memory dump " + (dumpFileUri == null ? "could not be written" : "written to " + dumpFileUri));
                    } catch (final Throwable t) {
                        // best effort only, the app is going down anyway: never let the dump hide the original crash
                        Log.w("Error writing dump", t);
                    }
                }
            }

            // Keep app running if c:geo is not involved. Only the affected thread will end.
            // (Consequence: Those exceptions are not reported to play console, as the default handler always terminates the app)
            if (canBeIgnored(ex, thread == Looper.getMainLooper().getThread())) {
                Log.w("UncaughtException: no c:geo code in stacktrace of background thread '" + thread.getName() + "', app keeps running");
                return;
            }

            // Show "c:geo crashed" activity
            showCrashActivity(context, ex);

            // Call the default handler - IMPORTANT!: e.g. needed to automatically report crashes via play console
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, ex);
            }
        });
    }

    private static void showCrashActivity(final Context context, final Throwable ex) {
        final StringWriter stackTrace = new StringWriter();
        ex.printStackTrace(new PrintWriter(stackTrace));

        final Intent intent = new Intent(context, CrashActivity.class);
        intent.putExtra(CrashActivity.EXTRA_ERROR, stackTrace.toString());
        intent.putExtra(CrashActivity.EXTRA_CGEO_INVOLVED, containsCgeoCode(ex));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); // Required if starting activity from non-activity context

        context.startActivity(intent);
    }

    /**
     * Checks whether the app may continue to run after the given uncaught throwable. This requires that
     * - no c:geo code is involved,
     * - it did not happen on the main thread (whose message loop has already ended, so the app would freeze), and
     * - no {@link Error} (like {@link OutOfMemoryError}) is involved, as app state is unreliable afterwards
     */
    static boolean canBeIgnored(@NonNull final Throwable throwable, final boolean isMainThread) {
        return !isMainThread && !containsError(throwable) && !containsCgeoCode(throwable);
    }

    /**
     * Checks whether the stacktrace of the given throwable (including its causes and suppressed exceptions)
     * contains at least one call to a c:geo method.
     * Only stack frames are checked, as exception messages may contain the c:geo package name for pure framework crashes, too.
     */
    static boolean containsCgeoCode(@NonNull final Throwable throwable) {
        for (final Throwable current : getAllThrowables(throwable)) {
            for (final StackTraceElement element : current.getStackTrace()) {
                if (element.getClassName().startsWith(CGEO_PACKAGE_PREFIX)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsError(@NonNull final Throwable throwable) {
        for (final Throwable current : getAllThrowables(throwable)) {
            if (current instanceof Error) {
                return true;
            }
        }
        return false;
    }

    /** returns the given throwable and all of its (direct and indirect) causes and suppressed exceptions */
    @NonNull
    private static Set<Throwable> getAllThrowables(@NonNull final Throwable throwable) {
        // causes may be cyclic, so remember what has been visited already
        final Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        final Deque<Throwable> toCheck = new ArrayDeque<>();
        toCheck.add(throwable);
        while (!toCheck.isEmpty()) {
            final Throwable current = toCheck.remove();
            if (!visited.add(current)) {
                continue;
            }
            if (current.getCause() != null) {
                toCheck.add(current.getCause());
            }
            Collections.addAll(toCheck, current.getSuppressed());
            if (current instanceof CompositeException) {
                // RxJava exposes the stacktraces of aggregated exceptions only as message text of the cause
                toCheck.addAll(((CompositeException) current).getExceptions());
            }
        }
        return visited;
    }
}
