package cgeo.geocaching.models;

import java.util.Collections;
import java.util.List;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class GeocachePersonalNoteImagesTest {

    private static List<Image> noteImages(final String guid) {
        return Collections.singletonList(new Image.Builder()
                .setServiceImageId(guid)
                .setUrl("https://img.geocaching.com/large/" + guid + ".png")
                .setCategory(Image.ImageCategory.NOTE)
                .build());
    }

    @Test
    public void unknownImagesAreTakenFromStoredCache() {
        final Geocache stored = new Geocache();
        stored.setGeocode("GC1234");
        stored.setPersonalNoteImages(noteImages("stored"));

        final Geocache refreshed = new Geocache();
        refreshed.setGeocode("GC1234");
        // retrieving the images failed: null = unknown

        refreshed.gatherMissingFrom(stored);

        assertThat(refreshed.getPersonalNoteImages()).isEqualTo(stored.getPersonalNoteImages());
    }

    @Test
    public void retrievedImagesReplaceStoredOnes() {
        final Geocache stored = new Geocache();
        stored.setGeocode("GC1234");
        stored.setPersonalNoteImages(noteImages("stored"));

        final Geocache refreshed = new Geocache();
        refreshed.setGeocode("GC1234");
        refreshed.setPersonalNoteImages(Collections.emptyList()); // all images were removed on the website

        refreshed.gatherMissingFrom(stored);

        assertThat(refreshed.getPersonalNoteImages()).isEmpty();
        assertThat(refreshed.hasPersonalNoteImagesSet()).isTrue();
    }

    @Test
    public void personalNoteImagesAreNoSpoilers() {
        final Geocache cache = new Geocache();
        cache.setGeocode("GC1234");
        cache.setPersonalNoteImages(noteImages("note"));

        assertThat(cache.getSpoilers()).isEmpty();
        assertThat(cache.getFilteredSpoilers()).isEmpty();
    }

    @Test
    public void exportedNoteGetsImageUrlsAppended() {
        final Geocache cache = new Geocache();
        cache.setGeocode("GC1234");
        cache.setPersonalNote("my note");
        cache.setPersonalNoteImages(noteImages("note"));

        assertThat(cache.getPersonalNoteWithImageUrls()).isEqualTo("my note\nhttps://img.geocaching.com/note.png");
    }

    @Test
    public void exportedNoteWithoutTextContainsOnlyImageUrls() {
        final Geocache cache = new Geocache();
        cache.setGeocode("GC1234");
        cache.setPersonalNoteImages(noteImages("note"));

        assertThat(cache.getPersonalNoteWithImageUrls()).isEqualTo("https://img.geocaching.com/note.png");
    }

    @Test
    public void exportedNoteDoesNotRepeatContainedUrls() {
        final Geocache cache = new Geocache();
        cache.setGeocode("GC1234");
        cache.setPersonalNote("see https://img.geocaching.com/large/note.png");
        cache.setPersonalNoteImages(noteImages("note"));

        assertThat(cache.getPersonalNoteWithImageUrls()).isEqualTo("see https://img.geocaching.com/large/note.png");
    }

    @Test
    public void exportedNoteIsNullWithoutNoteAndImages() {
        final Geocache cache = new Geocache();
        cache.setGeocode("GC1234");

        assertThat(cache.getPersonalNoteWithImageUrls()).isNull();
    }

    @Test
    public void noteImagesComeRightAfterOwnImagesInGallery() {
        assertThat(Image.ImageCategory.NOTE.compareTo(Image.ImageCategory.OWN)).isPositive();
        assertThat(Image.ImageCategory.NOTE.compareTo(Image.ImageCategory.LISTING)).isNegative();
        assertThat(Image.ImageCategory.NOTE.compareTo(Image.ImageCategory.LOG)).isNegative();
    }
}
