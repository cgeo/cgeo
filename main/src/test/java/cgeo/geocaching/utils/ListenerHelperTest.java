package cgeo.geocaching.utils;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class ListenerHelperTest {

    @Test
    public void testListenerIdsArePositive() {
        final ListenerHelper<String> helper = new ListenerHelper<>();
        assertThat(helper.addListener("one")).isPositive();
        assertThat(helper.addListener("two")).isPositive();
    }

    @Test
    public void testRemoveUnknownIdIsNoOp() {
        final ListenerHelper<String> helper = new ListenerHelper<>();
        // an uninitialized listener id (0) must not remove anything
        assertThat(helper.removeListener(0)).isNull();

        final int id = helper.addListener("one");
        assertThat(helper.removeListener(0)).isNull();
        assertThat(helper.removeListener(id + 1)).isNull();
        assertThat(helper.size()).isEqualTo(1);
    }

    @Test
    public void testRemoveAndReAddKeepsSingleListener() {
        final ListenerHelper<String> helper = new ListenerHelper<>();
        int id = 0;
        for (int i = 0; i < 3; i++) {
            helper.removeListener(id);
            id = helper.addListener("listener");
        }
        assertThat(helper.size()).isEqualTo(1);
        assertThat(helper.removeListener(id)).isEqualTo("listener");
        assertThat(helper.size()).isZero();
    }
}
