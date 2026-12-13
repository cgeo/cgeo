package cgeo.geocaching.log;

import cgeo.geocaching.test.mock.ConfigurableMockedCache;

import java.util.EnumSet;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class LogUtilsTest {

    @Test
    public void trimForPublishingRemovesLeadingAndTrailingWhitespace() {
        // #6631: the offline draft is kept verbatim, but publishing trims outer whitespace
        assertThat(LogUtils.trimForPublishing("\n\n\nmy signature")).isEqualTo("my signature");
        assertThat(LogUtils.trimForPublishing("text\n\n")).isEqualTo("text");
    }

    @Test
    public void trimForPublishingKeepsInnerNewlines() {
        assertThat(LogUtils.trimForPublishing("my text\n\n\nmy signature")).isEqualTo("my text\n\n\nmy signature");
    }

    @Test
    public void trimForPublishingHandlesNull() {
        assertThat(LogUtils.trimForPublishing(null)).isEqualTo("");
    }

    @Test
    public void adaptAfterTempDisableOffersReadyToSearch() {
        // own OC cache, log types as reported by the server while the cache was still active
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        cache.setIsOwner(true);
        cache.setSubmittableLogTypes(EnumSet.of(LogType.NOTE, LogType.TEMP_DISABLE_LISTING, LogType.ARCHIVE));
        assertThat(cache.getPossibleLogTypes()).doesNotContain(LogType.ENABLE_LISTING);

        LogUtils.adaptCacheCommonsAfterLogging(cache, cache.getLoggingManager(), null,
                new LogEntry.Builder().setLogType(LogType.TEMP_DISABLE_LISTING).build());

        assertThat(cache.isDisabled()).isTrue();
        // the server's set belonged to the old state
        assertThat(cache.getSubmittableLogTypes()).isNull();
        assertThat(cache.getPossibleLogTypes()).contains(LogType.ENABLE_LISTING).doesNotContain(LogType.TEMP_DISABLE_LISTING);
    }
}
