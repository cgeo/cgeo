package cgeo.geocaching.connector.gc;

import cgeo.geocaching.models.Image;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class GCWebAPITest {

    @Test
    public void formatCoordinates() {
        assertThat(GCWebAPI.formatCoordinates(51.5, -0.1)).isEqualTo("51.5,-0.1");
        assertThat(GCWebAPI.formatCoordinates(48.123456, 11.654321)).isEqualTo("48.123456,11.654321");
        assertThat(GCWebAPI.formatCoordinates(0.0, 0.0)).isEqualTo("0.0,0.0");
    }

    @Test
    public void formatCoordinatesCloseToZeroWithoutScientificNotation() {
        // W 0° 00.001' and S 0° 00.001'
        final double minute = 0.001 / 60;
        assertThat(String.valueOf(-minute)).contains("E"); // what was sent before
        assertThat(GCWebAPI.formatCoordinates(-minute, -minute)).isEqualTo("-0.000016666666666666667,-0.000016666666666666667");
        assertThat(GCWebAPI.formatCoordinates(51.4, 0.0005)).isEqualTo("51.4,0.00050");
    }

    @Test
    public void convertPersonalNoteImages() throws Exception {
        // response of GET /web/v1/geocaches/{code}/notes/images (structure as of 12/2026, values made up)
        final String json = "[{\"guid\":\"11111111-2222-3333-4444-555555555555\","
                + "\"url\":\"https://img.geocaching.com/large/11111111-2222-3333-4444-555555555555.png\","
                + "\"thumbnailUrl\":\"https://img.geocaching.com/thumb/11111111-2222-3333-4444-555555555555.png\","
                + "\"someNewField\":42},"
                + "{\"guid\":\"no-url\"}]";
        final GCWebAPI.PersonalNoteImage[] response = new ObjectMapper().readValue(json, GCWebAPI.PersonalNoteImage[].class);

        final List<Image> images = GCWebAPI.convertPersonalNoteImages(response);

        assertThat(images).hasSize(1); // entry without url is skipped
        assertThat(images.get(0).serviceImageId).isEqualTo("11111111-2222-3333-4444-555555555555");
        // c:geo works with the full scale image url and applies the configured gc.com image size itself
        assertThat(images.get(0).getUrl()).isEqualTo("https://img.geocaching.com/11111111-2222-3333-4444-555555555555.png");
        assertThat(images.get(0).category).isEqualTo(Image.ImageCategory.NOTE);
    }

    @Test
    public void convertPersonalNoteImagesEmptyAndInvalid() {
        assertThat(GCWebAPI.convertPersonalNoteImages(new GCWebAPI.PersonalNoteImage[0])).isEmpty();
        assertThat(GCWebAPI.convertPersonalNoteImages(null)).isNull();
    }
}
