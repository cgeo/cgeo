package cgeo.geocaching.connector.internal;

import cgeo.geocaching.enumerations.WaypointType;
import cgeo.geocaching.location.Geopoint;
import cgeo.geocaching.models.Waypoint;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class InternalCacheSubmitTest {

    private static Waypoint waypoint(final WaypointType type, final boolean withCoords) {
        final Waypoint waypoint = new Waypoint("wp", type, true);
        if (withCoords) {
            waypoint.setCoords(new Geopoint(48.4, 8.6));
        }
        return waypoint;
    }

    @Test
    public void testOwnWaypointsWithCoordinatesAreSent() {
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.PARKING, true), false)).isTrue();
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.STAGE, true), false)).isTrue();
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.TRAILHEAD, true), false)).isTrue();
    }

    @Test
    public void testWaypointsWithoutCoordinatesAreNotSent() {
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.PARKING, false), true)).isFalse();
    }

    @Test
    public void testOriginalAndGeneratedAreNotSent() {
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.ORIGINAL, true), true)).isFalse();
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.GENERATED, true), true)).isFalse();
    }

    @Test
    public void testFinalOnlyWherePlatformHidesIt() {
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.FINAL, true), false)).isFalse();
        assertThat(InternalCacheSubmit.isSent(waypoint(WaypointType.FINAL, true), true)).isTrue();
    }

    @Test
    public void testPlainTextKeepsLineBreaks() {
        assertThat(InternalCacheSubmit.plain("First line\nsecond line\n\nNew paragraph\n")).isEqualTo("First line\nsecond line\n\nNew paragraph");
        assertThat(InternalCacheSubmit.plain(null)).isEmpty();
    }
}
