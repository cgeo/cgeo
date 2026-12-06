package cgeo.geocaching.network;

import cgeo.geocaching.utils.ImageUtils.ContainerDrawable;
import cgeo.geocaching.utils.ImageUtils.LineHeightContainerDrawable;

import android.graphics.drawable.BitmapDrawable;
import android.widget.TextView;

import io.reactivex.rxjava3.core.Observable;

/**
 * Specialized image class for fetching and displaying smileys in the log book.
 */
public class SmileyImage extends HtmlImage {

    public SmileyImage(final String geocode, final TextView view) {
        super(geocode, false, false, view, false);
    }

    @Override
    protected ContainerDrawable getContainerDrawable(final TextView view, final Observable<BitmapDrawable> drawable) {
        return new LineHeightContainerDrawable(view, drawable);
    }

}
