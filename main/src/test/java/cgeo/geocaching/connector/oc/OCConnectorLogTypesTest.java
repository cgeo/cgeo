package cgeo.geocaching.connector.oc;

import cgeo.geocaching.log.LogType;
import cgeo.geocaching.test.mock.ConfigurableMockedCache;

import java.util.EnumSet;

import org.junit.Test;
import static org.assertj.core.api.Java6Assertions.assertThat;

public class OCConnectorLogTypesTest {

    @Test
    public void withoutServerSetTheStaticListIsUsed() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        assertThat(cache.getSubmittableLogTypes()).isNull();

        assertThat(cache.getPossibleLogTypes()).contains(LogType.FOUND_IT, LogType.DIDNT_FIND_IT, LogType.NOTE);
    }

    @Test
    public void serverSetRestrictsTheList() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        // e.g. already found: the server no longer offers "Found it"
        cache.setSubmittableLogTypes(EnumSet.of(LogType.DIDNT_FIND_IT, LogType.NOTE));

        assertThat(cache.getPossibleLogTypes()).containsOnly(LogType.DIDNT_FIND_IT, LogType.NOTE);
    }

    @Test
    public void serverSetDoesNotAddTypesTheConnectorDoesNotOffer() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        // owner log types reported by the server are not offered for a foreign cache
        cache.setSubmittableLogTypes(EnumSet.of(LogType.NOTE, LogType.TEMP_DISABLE_LISTING, LogType.ARCHIVE));

        assertThat(cache.getPossibleLogTypes()).containsOnly(LogType.NOTE);
    }

    @Test
    public void ownerLogTypesFollowTheServerSet() {
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        cache.setIsOwner(true);
        cache.setSubmittableLogTypes(EnumSet.of(LogType.NOTE, LogType.TEMP_DISABLE_LISTING, LogType.ARCHIVE));

        assertThat(cache.getPossibleLogTypes()).containsOnly(LogType.NOTE, LogType.TEMP_DISABLE_LISTING, LogType.ARCHIVE);
    }

    @Test
    public void emptyServerSetMeansNothingCanBeLogged() {
        // e.g. a locked cache: no logs can be written
        final ConfigurableMockedCache cache = new ConfigurableMockedCache("OC1234");
        cache.setSubmittableLogTypes(EnumSet.noneOf(LogType.class));

        assertThat(cache.getPossibleLogTypes()).isEmpty();
    }
}
