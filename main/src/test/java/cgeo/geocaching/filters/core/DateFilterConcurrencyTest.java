package cgeo.geocaching.filters.core;

import cgeo.geocaching.utils.JsonUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Parsing and formatting of dates in filters is done from several threads at once.
 * java.text.SimpleDateFormat is not thread-safe, so these threads must not share one instance.
 */
public class DateFilterConcurrencyTest {

    private static final int THREADS = 8;
    private static final int ITERATIONS = 2000;

    @Test
    public void jsonUtilsParsesAndFormatsInParallel() throws Exception {
        runInParallel(thread -> {
            // every thread uses its own date, so mixed up internal state becomes visible
            final Date date = new GregorianCalendar(2001 + thread, thread, 1 + thread, thread, 10 + thread, 20 + thread).getTime();
            final String expected = JsonUtils.fromDate(date).asText();
            return () -> {
                final JsonNode node = JsonUtils.fromDate(date);
                assertThat(node.asText()).isEqualTo(expected);
                assertThat(JsonUtils.toDate(node, null)).isEqualTo(date);
            };
        });
    }

    @Test
    public void dateFilterParsesAndFormatsInParallel() throws Exception {
        runInParallel(thread -> {
            final Date min = new GregorianCalendar(2001 + thread, thread, 1 + thread).getTime();
            final Date max = new GregorianCalendar(2011 + thread, thread, 11 + thread).getTime();
            final List<String> config = Arrays.asList(
                    (2001 + thread) + "-0" + (1 + thread) + "-0" + (1 + thread),
                    (2011 + thread) + "-0" + (1 + thread) + "-" + (11 + thread),
                    "false", "-1", "-1", "false");
            return () -> {
                final DateFilter filter = new DateFilter();
                filter.setConfig(config);
                assertThat(filter.getMinDate()).isEqualTo(min);
                assertThat(filter.getMaxDate()).isEqualTo(max);
                assertThat(filter.getConfig()).isEqualTo(config);

                // ignoreYear uses the separate month/day format
                final Calendar inRange = new GregorianCalendar(1990, thread, 1 + thread);
                filter.setIgnoreYear(true);
                assertThat(filter.matches(inRange.getTime())).isTrue();
            };
        });
    }

    private interface Step {
        void run() throws Exception;
    }

    private interface StepFactory {
        Step create(int thread);
    }

    private static void runInParallel(final StepFactory factory) throws Exception {
        final ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            final CyclicBarrier start = new CyclicBarrier(THREADS);
            final List<Callable<Void>> tasks = new ArrayList<>();
            for (int thread = 0; thread < THREADS; thread++) {
                final Step step = factory.create(thread);
                tasks.add(() -> {
                    start.await();
                    for (int i = 0; i < ITERATIONS; i++) {
                        step.run();
                    }
                    return null;
                });
            }
            for (Future<Void> result : executor.invokeAll(tasks)) {
                result.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
