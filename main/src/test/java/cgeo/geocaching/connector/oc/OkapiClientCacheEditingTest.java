package cgeo.geocaching.connector.oc;

import cgeo.geocaching.connector.capability.CacheCreationCapability;
import cgeo.geocaching.enumerations.CacheSize;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.network.Parameters;
import cgeo.geocaching.utils.JsonUtils;

import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class OkapiClientCacheEditingTest {

    private static Geocache withStatus(final String status) {
        final Geocache cache = new Geocache();
        OkapiClient.setStatus(cache, status);
        return cache;
    }

    @Test
    public void testUnpublishedIsShownAsDisabled() {
        final Geocache cache = withStatus("Unpublished");
        assertThat(cache.isUnpublished()).isTrue();
        assertThat(cache.isDisabled()).isTrue();
        assertThat(cache.isArchived()).isFalse();
    }

    @Test
    public void testOtherStatusesAreNotUnpublished() {
        final Geocache available = withStatus("Available");
        assertThat(available.isUnpublished()).isFalse();
        assertThat(available.isDisabled()).isFalse();
        assertThat(available.isArchived()).isFalse();

        final Geocache disabled = withStatus("Temporarily unavailable");
        assertThat(disabled.isUnpublished()).isFalse();
        assertThat(disabled.isDisabled()).isTrue();

        final Geocache archived = withStatus("Archived");
        assertThat(archived.isUnpublished()).isFalse();
        assertThat(archived.isArchived()).isTrue();
    }

    private static Map<String, String> asMap(final Parameters params) {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final ImmutablePair<String, String> pair : params) {
            map.put(pair.left, pair.right);
        }
        return map;
    }

    @Test
    public void testUpdateSendsOnlyTheChange() {
        final CacheCreationCapability.ListingChange change = new CacheCreationCapability.ListingChange();
        change.hint = "under the oak";
        assertThat(asMap(OkapiClient.updateParameters("OC1234", change)))
                .containsOnlyKeys("cache_code", "hint2")
                .containsEntry("cache_code", "OC1234")
                .containsEntry("hint2", "under the oak");
    }

    @Test
    public void testUpdateParameterNamesAndFormats() {
        final CacheCreationCapability.ListingChange change = new CacheCreationCapability.ListingChange();
        change.name = "New name";
        change.size = CacheSize.SMALL;
        change.difficulty = 2.5f;
        change.terrain = 2f;
        change.shortDescription = "short";
        change.description = "long";
        change.logPassword = "root word";
        assertThat(asMap(OkapiClient.updateParameters("OC1234", change)))
                .containsEntry("cache_name", "New name")
                .containsEntry("size2", "small")
                .containsEntry("difficulty", "2.5")
                .containsEntry("terrain", "2.0")
                .containsEntry("short_description", "short")
                .containsEntry("description", "long")
                .containsEntry("passwd", "root word")
                .doesNotContainKeys("hint2", "publish");
    }

    @Test
    public void testPublishOnly() {
        final CacheCreationCapability.ListingChange change = new CacheCreationCapability.ListingChange();
        change.publishNow = true;
        assertThat(change.isEmpty()).isFalse();
        assertThat(asMap(OkapiClient.updateParameters("OC1234", change)))
                .containsOnlyKeys("cache_code", "publish")
                .containsEntry("publish", "now");
    }

    @Test
    public void testEmptyChange() {
        assertThat(new CacheCreationCapability.ListingChange().isEmpty()).isTrue();
    }

    @Test
    public void testDescLangOnlyWithTexts() {
        final CacheCreationCapability.ListingChange texts = new CacheCreationCapability.ListingChange();
        texts.language = "de";
        texts.hint = "unter der Eiche";
        assertThat(asMap(OkapiClient.updateParameters("OC1234", texts))).containsEntry("desc_lang", "de");

        final CacheCreationCapability.ListingChange nameOnly = new CacheCreationCapability.ListingChange();
        nameOnly.language = "de";
        nameOnly.name = "Neuer Name";
        assertThat(asMap(OkapiClient.updateParameters("OC1234", nameOnly))).doesNotContainKey("desc_lang");
        final CacheCreationCapability.ListingChange languageOnly = new CacheCreationCapability.ListingChange();
        languageOnly.language = "de";
        assertThat(languageOnly.isEmpty()).isTrue();
    }

    private static JsonNode json(final String text) throws Exception {
        return JsonUtils.reader.readTree(text);
    }

    @Test
    public void testListingTextsInPreferredLanguage() throws Exception {
        final JsonNode response = json("{\"name\":\"Eiche\",\"short_descriptions\":{\"de\":\"kurz\",\"en\":\"short\"},"
                + "\"descriptions\":{\"de\":\"<p>Text</p>\",\"en\":\"<p>Text en</p>\"},\"hints2\":{\"de\":\"Wurzel\",\"en\":\"root\"}}");
        final CacheCreationCapability.ListingTexts en = OkapiClient.parseListingTexts(response, "en|de");
        assertThat(en.language).isEqualTo("en");
        assertThat(en.shortDescription).isEqualTo("short");
        assertThat(en.description).isEqualTo("<p>Text en</p>");
        assertThat(en.hint).isEqualTo("root");
        assertThat(en.name).isEqualTo("Eiche");

        final CacheCreationCapability.ListingTexts de = OkapiClient.parseListingTexts(response, "fr|de|en");
        assertThat(de.language).isEqualTo("de");
        assertThat(de.hint).isEqualTo("Wurzel");
    }

    @Test
    public void testListingTextsWithoutPreferredLanguage() throws Exception {
        final JsonNode response = json("{\"name\":\"Eik\",\"short_descriptions\":{},\"descriptions\":{\"nl\":\"<p>Tekst</p>\"},\"hints2\":{}}");
        final CacheCreationCapability.ListingTexts texts = OkapiClient.parseListingTexts(response, "de|en");
        assertThat(texts.language).isEqualTo("nl");
        assertThat(texts.shortDescription).isEmpty();
        assertThat(texts.hint).isEmpty();
    }

    @Test
    public void testNoListingTexts() throws Exception {
        assertThat(OkapiClient.parseListingTexts(json("{\"name\":\"x\",\"descriptions\":{}}"), "en")).isNull();
    }
}
