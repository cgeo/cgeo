package cgeo.geocaching.utils;

import cgeo.geocaching.BuildConfig;

import java.util.regex.Matcher;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class ImageUtilsGcHostedImageTest {

    private static String imageName(final String url) {
        final Matcher matcher = ImageUtils.PATTERN_GC_HOSTED_IMAGE.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    @Test
    public void testPublicImageHosts() {
        assertThat(imageName("https://img.geocaching.com/cache/large/1711f8a1-796a.jpg")).isEqualTo("1711f8a1-796a.jpg");
        assertThat(imageName("https://imgcdn.geocaching.com/cache/log/large/f2a1-9c.jpg")).isEqualTo("f2a1-9c.jpg");
        assertThat(imageName("http://img.geocaching.com:443/track/display/0a1b.png")).isEqualTo("0a1b.png");
    }

    @Test
    public void testConfiguredImageHosts() {
        assertThat(imageName("https://" + BuildConfig.HOST_GEOCACHING_IMAGES + "/cache/large/a.jpg")).isEqualTo("a.jpg");
        assertThat(imageName("https://" + BuildConfig.HOST_GEOCACHING_IMAGES_CDN + "/cache/log/large/b.jpg")).isEqualTo("b.jpg");
    }

    @Test
    public void testOtherHosts() {
        assertThat(imageName("https://example.com/cache/large/a.jpg")).isNull();
        assertThat(imageName("https://imgXgeocaching.com/cache/large/a.jpg")).isNull();
    }
}
