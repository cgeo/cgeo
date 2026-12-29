package cgeo.geocaching.storage;

import cgeo.geocaching.connector.internal.InternalConnector;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class DataStorePrefixRangeTest {

    @Test
    public void upperBoundIncrementsLastCharacter() {
        assertThat(DataStore.getPrefixUpperBound("ZZ")).isEqualTo("Z[");
        assertThat(DataStore.getPrefixUpperBound("GC")).isEqualTo("GD");
        assertThat(DataStore.getPrefixUpperBound("A")).isEqualTo("B");
    }

    @Test
    public void upperBoundRejectsInvalidPrefix() {
        assertThatThrownBy(() -> DataStore.getPrefixUpperBound("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DataStore.getPrefixUpperBound("A" + Character.MAX_VALUE)).isInstanceOf(IllegalArgumentException.class);
    }

    /** the range condition must select exactly those values which the former SUBSTR condition selected */
    @Test
    public void rangeIsEquivalentToPrefixMatch() {
        final String prefix = InternalConnector.PREFIX;
        final String upper = DataStore.getPrefixUpperBound(prefix);
        final String[] samples = {"ZZ", "ZZ0", "ZZ1000", "ZZZZZZ", "ZZ" + Character.MAX_VALUE, "Z", "ZY999", "Z[", "Z[0", "Za", "zz1", "GC12345", "", "ZZ\u00e4"};
        for (String value : samples) {
            final boolean inRange = value.compareTo(prefix) >= 0 && value.compareTo(upper) < 0;
            assertThat(inRange).as(value).isEqualTo(value.startsWith(prefix));
        }
    }

    @Test
    public void whereClause() {
        assertThat(DataStore.whereColumnStartsWith("geocode")).isEqualTo("geocode >= ? AND geocode < ?");
    }
}
