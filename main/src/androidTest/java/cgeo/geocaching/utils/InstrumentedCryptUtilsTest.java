package cgeo.geocaching.utils;

import android.graphics.Typeface;
import android.text.NoCopySpan;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BulletSpan;
import android.text.style.QuoteSpan;
import android.text.style.StyleSpan;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class InstrumentedCryptUtilsTest {

    @Test
    public void rot13KeepsParagraphSpansInPlace() {
        final SpannableStringBuilder text = new SpannableStringBuilder("Intro bold\nfirst\nsecond\nquote\n");
        final StyleSpan bold = new StyleSpan(Typeface.BOLD);
        final BulletSpan first = new BulletSpan();
        final BulletSpan second = new BulletSpan();
        final QuoteSpan quote = new QuoteSpan();
        text.setSpan(bold, 6, 10, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(first, 11, 17, Spanned.SPAN_PARAGRAPH);
        text.setSpan(second, 17, 24, Spanned.SPAN_PARAGRAPH);
        text.setSpan(quote, 24, 30, Spanned.SPAN_PARAGRAPH);
        text.setSpan(new NoCopySpan.Concrete(), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        final Spanned decrypted = (Spanned) CryptUtils.rot13(text);

        assertThat(decrypted.toString()).isEqualTo(CryptUtils.rot13(text.toString()));
        for (final Object span : new Object[]{bold, first, second, quote}) {
            assertThat(decrypted.getSpanStart(span)).isEqualTo(text.getSpanStart(span));
            assertThat(decrypted.getSpanEnd(span)).isEqualTo(text.getSpanEnd(span));
        }
        assertThat(decrypted.getSpans(0, decrypted.length(), NoCopySpan.class)).isEmpty();
    }
}
