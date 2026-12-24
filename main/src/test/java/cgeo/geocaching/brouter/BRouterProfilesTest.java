package cgeo.geocaching.brouter;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import btools.expressions.ProfileProvider;
import btools.router.ProfileCache;
import btools.router.RoutingContext;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the bundled routing profiles and lookup table can be used with the BRouter library
 */
public class BRouterProfilesTest {

    private static final String[] PROFILES = {"car_eco", "car_fast", "dummy", "fastbike", "moped", "shortest", "trekking"};

    private static final ProfileProvider RESOURCES = new ProfileProvider() {
        @Override
        public InputStream open(final String fileName) throws IOException {
            return new FileInputStream(getFile(fileName));
        }

        @Override
        public long lastModified(final String fileName) {
            return getFile(fileName).lastModified();
        }

        private File getFile(final String fileName) {
            return new File("src/main/res/raw", "routing_" + fileName);
        }
    };

    private static RoutingContext parse(final String profile) {
        final RoutingContext rc = new RoutingContext();
        rc.profileProvider = RESOURCES;
        rc.localFunction = profile + BRouterConstants.BROUTER_PROFILE_FILEEXTENSION;
        ProfileCache.parseProfile(rc);
        return rc;
    }

    @Test
    public void allBundledProfilesAreTested() {
        final String[] files = new File("src/main/res/raw").list((dir, name) -> name.startsWith("routing_") && name.endsWith(BRouterConstants.BROUTER_PROFILE_FILEEXTENSION));
        assertThat(files).hasSize(PROFILES.length);
    }

    @Test
    public void bundledProfilesCanBeParsed() {
        for (String profile : PROFILES) {
            final RoutingContext rc = parse(profile);
            assertThat(rc.expctxWay.meta.lookupVersion).as(profile).isEqualTo((short) 11);
            ProfileCache.releaseProfile(rc);
        }
    }

    @Test
    public void transportModes() {
        assertThat(parse("car_eco").carMode).isTrue();
        assertThat(parse("trekking").bikeMode).isTrue();
        assertThat(parse("shortest").footMode).isTrue();
    }
}
