package cgeo.geocaching.utils;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;

import androidx.annotation.NonNull;

/** Scales a complete drawable in canvas coordinates, preserving its original layer layout. */
public final class CanvasScaledDrawable extends DrawableWrapper {

    private final int sourceWidth;
    private final int sourceHeight;
    private final int intrinsicWidth;
    private final int intrinsicHeight;

    public CanvasScaledDrawable(@NonNull final Drawable drawable, final float factor) {
        super(drawable);
        sourceWidth = drawable.getIntrinsicWidth();
        sourceHeight = drawable.getIntrinsicHeight();
        if (sourceWidth <= 0 || sourceHeight <= 0 || factor <= 0 || Float.isNaN(factor) || Float.isInfinite(factor)) {
            throw new IllegalArgumentException("Positive intrinsic dimensions and a finite positive scale are required");
        }
        intrinsicWidth = Math.max(1, Math.round(sourceWidth * factor));
        intrinsicHeight = Math.max(1, Math.round(sourceHeight * factor));
        drawable.setBounds(0, 0, sourceWidth, sourceHeight);
    }

    @Override
    protected void onBoundsChange(final Rect bounds) {
        // Keep the child layout in source coordinates even when nested in a LayerDrawable.
        getDrawable().setBounds(0, 0, sourceWidth, sourceHeight);
    }

    @Override
    public int getIntrinsicWidth() {
        return intrinsicWidth;
    }

    @Override
    public int getIntrinsicHeight() {
        return intrinsicHeight;
    }

    @Override
    public void draw(@NonNull final Canvas canvas) {
        final Rect bounds = getBounds();
        if (bounds.isEmpty()) {
            return;
        }
        final int saved = canvas.save();
        try {
            canvas.translate(bounds.left, bounds.top);
            canvas.scale(bounds.width() / (float) sourceWidth, bounds.height() / (float) sourceHeight);
            super.draw(canvas);
        } finally {
            canvas.restoreToCount(saved);
        }
    }
}
