package cgeo.geocaching.utils;

import io.reactivex.rxjava3.exceptions.CompositeException;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class CgeoUncaughtExceptionHandlerTest {

    private static final String CGEO_CLASS = "cgeo.geocaching.CacheListActivity";
    private static final String FRAMEWORK_CLASS = "android.app.ActivityThread";

    private static <T extends Throwable> T withStack(final T throwable, final String... classNames) {
        final StackTraceElement[] stack = new StackTraceElement[classNames.length];
        for (int i = 0; i < classNames.length; i++) {
            stack[i] = new StackTraceElement(classNames[i], "method", "File.java", i + 1);
        }
        throwable.setStackTrace(stack);
        return throwable;
    }

    @Test
    public void cgeoFrame() {
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(
                withStack(new RuntimeException(), FRAMEWORK_CLASS, CGEO_CLASS, FRAMEWORK_CLASS))).isTrue();
    }

    @Test
    public void frameworkOnly() {
        // package name in message or in the middle of a class name must not count
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(
                withStack(new RuntimeException("Unable to start " + CGEO_CLASS), FRAMEWORK_CLASS, "org.cgeo.Other", "cgeox.Other"))).isFalse();
    }

    @Test
    public void emptyStack() {
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(withStack(new RuntimeException()))).isFalse();
    }

    @Test
    public void cgeoFrameInCause() {
        final Throwable cause = withStack(new IllegalStateException(), CGEO_CLASS);
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(
                withStack(new RuntimeException(cause), FRAMEWORK_CLASS))).isTrue();
    }

    @Test
    public void cgeoFrameInSuppressed() {
        final Throwable ex = withStack(new RuntimeException(), FRAMEWORK_CLASS);
        ex.addSuppressed(withStack(new IllegalStateException(), CGEO_CLASS));
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(ex)).isTrue();
    }

    @Test
    public void cgeoFrameInCompositeException() {
        final Throwable first = withStack(new RuntimeException(), FRAMEWORK_CLASS);
        final Throwable second = withStack(new RuntimeException(), CGEO_CLASS);
        final Throwable composite = withStack(new CompositeException(first, second), FRAMEWORK_CLASS);
        withStack(composite.getCause(), FRAMEWORK_CLASS);
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(composite)).isTrue();
    }

    @Test
    public void cyclicCauses() {
        final Throwable first = withStack(new RuntimeException(), FRAMEWORK_CLASS);
        final Throwable second = withStack(new RuntimeException(first), FRAMEWORK_CLASS);
        first.initCause(second);
        assertThat(CgeoUncaughtExceptionHandler.containsCgeoCode(first)).isFalse();
    }

    @Test
    public void ignoreOnlyForeignExceptionsOnBackgroundThreads() {
        final Throwable foreign = withStack(new RuntimeException(), FRAMEWORK_CLASS);
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(foreign, false)).isTrue();
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(foreign, true)).isFalse();

        final Throwable cgeo = withStack(new RuntimeException(), CGEO_CLASS);
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(cgeo, false)).isFalse();
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(cgeo, true)).isFalse();
    }

    @Test
    public void neverIgnoreErrors() {
        final Throwable error = withStack(new OutOfMemoryError(), FRAMEWORK_CLASS);
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(error, false)).isFalse();
        assertThat(CgeoUncaughtExceptionHandler.canBeIgnored(withStack(new RuntimeException(error), FRAMEWORK_CLASS), false)).isFalse();
    }
}
