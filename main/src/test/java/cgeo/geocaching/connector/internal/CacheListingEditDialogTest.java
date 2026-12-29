package cgeo.geocaching.connector.internal;

import cgeo.geocaching.connector.capability.CacheCreationCapability;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.models.Geocache;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class CacheListingEditDialogTest {

    private static final CacheListingEditDialog.Texts BEFORE = new CacheListingEditDialog.Texts("Name", "Short", "Long text", "Hint");

    private static Geocache cache() {
        final Geocache cache = new Geocache();
        cache.setSize(CacheSize.SMALL);
        cache.setDifficulty(2.5f);
        cache.setTerrain(1.5f);
        return cache;
    }

    @Test
    public void testNothingChanged() {
        final CacheCreationCapability.ListingChange change = CacheListingEditDialog.change(cache(), BEFORE, BEFORE,
                CacheSize.SMALL, 2.5f, 1.5f, "");
        assertThat(change.isEmpty()).isTrue();
    }

    @Test
    public void testOnlyChangedTextsAreSent() {
        final CacheListingEditDialog.Texts now = new CacheListingEditDialog.Texts("Name", "Short", "Long text", "Under the oak");
        final CacheCreationCapability.ListingChange change = CacheListingEditDialog.change(cache(), BEFORE, now,
                CacheSize.SMALL, 2.5f, 1.5f, "");
        assertThat(change.hint).isEqualTo("Under the oak");
        assertThat(change.name).isNull();
        assertThat(change.shortDescription).isNull();
        assertThat(change.description).isNull();
        assertThat(change.size).isNull();
        assertThat(change.difficulty).isNull();
        assertThat(change.terrain).isNull();
        assertThat(change.logPassword).isNull();
        assertThat(change.publishNow).isFalse();
    }

    @Test
    public void testEmptiedTextIsAChange() {
        final CacheListingEditDialog.Texts now = new CacheListingEditDialog.Texts("Name", "", "Long text", "Hint");
        final CacheCreationCapability.ListingChange change = CacheListingEditDialog.change(cache(), BEFORE, now,
                CacheSize.SMALL, 2.5f, 1.5f, "");
        assertThat(change.shortDescription).isEmpty();
    }

    @Test
    public void testChoices() {
        final CacheCreationCapability.ListingChange change = CacheListingEditDialog.change(cache(), BEFORE, BEFORE,
                CacheSize.MICRO, 3f, null, "");
        assertThat(change.size).isEqualTo(CacheSize.MICRO);
        assertThat(change.difficulty).isEqualTo(3f);
        assertThat(change.terrain).as("unset choice").isNull();
    }

    @Test
    public void testLogPasswordOnlyWhenTyped() {
        assertThat(CacheListingEditDialog.change(cache(), BEFORE, BEFORE, CacheSize.SMALL, 2.5f, 1.5f, "").logPassword).isNull();
        assertThat(CacheListingEditDialog.change(cache(), BEFORE, BEFORE, CacheSize.SMALL, 2.5f, 1.5f, "oak").logPassword).isEqualTo("oak");
    }
}
