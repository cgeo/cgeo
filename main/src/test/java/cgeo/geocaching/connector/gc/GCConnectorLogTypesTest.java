package cgeo.geocaching.connector.gc;

import cgeo.geocaching.log.LogType;
import cgeo.geocaching.log.ReportProblemType;
import cgeo.geocaching.test.mock.ConfigurableMockedCache;

import java.util.List;

import org.junit.Test;
import static org.assertj.core.api.Java6Assertions.assertThat;

public class GCConnectorLogTypesTest {

    @Test
    public void offlineLogTypesOfForeignCacheContainProblemReports() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("GC123");

        final List<LogType> offline = GCConnector.getInstance().getPossibleOfflineLogTypes(cache);
        assertThat(offline).contains(LogType.FOUND_IT, LogType.DIDNT_FIND_IT, LogType.NOTE, LogType.NEEDS_MAINTENANCE, LogType.NEEDS_ARCHIVE);

        // online, problem reports are no separate log types on GC
        final List<LogType> online = GCConnector.getInstance().getPossibleLogTypes(cache);
        assertThat(online).doesNotContain(LogType.NEEDS_MAINTENANCE, LogType.NEEDS_ARCHIVE);
    }

    @Test
    public void offlineLogTypesOfOwnCacheHaveNoFindsAndNoProblemReports() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("GC123");
        cache.setIsOwner(true);

        final List<LogType> offline = GCConnector.getInstance().getPossibleOfflineLogTypes(cache);
        assertThat(offline).contains(LogType.NOTE, LogType.OWNER_MAINTENANCE, LogType.TEMP_DISABLE_LISTING, LogType.ARCHIVE);
        assertThat(offline).doesNotContain(LogType.FOUND_IT, LogType.DIDNT_FIND_IT, LogType.NEEDS_MAINTENANCE, LogType.NEEDS_ARCHIVE);
    }

    @Test
    public void offlineLogTypesOfArchivedCacheHaveNoNeedsArchive() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("GC123");
        cache.setArchived(true);

        final List<LogType> offline = GCConnector.getInstance().getPossibleOfflineLogTypes(cache);
        assertThat(offline).contains(LogType.NEEDS_MAINTENANCE);
        assertThat(offline).doesNotContain(LogType.NEEDS_ARCHIVE);
    }

    @Test
    public void defaultReportProblemType() {
        final GCLoggingManager manager = new GCLoggingManager(new ConfigurableMockedCache("GC123"));

        assertThat(manager.getDefaultReportProblemType(LogType.NEEDS_MAINTENANCE)).isEqualTo(ReportProblemType.OTHER);
        assertThat(manager.getDefaultReportProblemType(LogType.NEEDS_ARCHIVE)).isEqualTo(ReportProblemType.ARCHIVE);
        assertThat(manager.getDefaultReportProblemType(LogType.NOTE)).isEqualTo(ReportProblemType.NO_PROBLEM);
        assertThat(manager.getDefaultReportProblemType(LogType.FOUND_IT)).isEqualTo(ReportProblemType.NO_PROBLEM);
    }
}
