package cgeo.geocaching.utils;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Composes static marker/icon drawables in floating point coordinates, without implicit child padding.
 * Nested compositions retain their logical dimensions; only the outer Android bounds are integers.
 * Each build/scale owns independent mutable children, so cached icons can be reused safely.
 * Leaf icons must provide ConstantState for copying; animated drawables are unsupported.
 */
public final class CompositeDrawable extends Drawable implements Drawable.Callback {

    private final float width;
    private final float height;
    private final Entry[] entries;
    private final int intrinsicWidth;
    private final int intrinsicHeight;
    private int alpha = 255;
    private ColorFilter colorFilter;

    private CompositeDrawable(final float width, final float height, final Entry[] entries) {
        requireSize(width, height);
        this.width = width;
        this.height = height;
        this.entries = entries;
        intrinsicWidth = Math.max(1, (int) Math.ceil(width));
        intrinsicHeight = Math.max(1, (int) Math.ceil(height));
        for (final Entry entry : entries) {
            entry.drawable.setCallback(this);
        }
    }

    public float getLogicalWidth() {
        return width;
    }

    public float getLogicalHeight() {
        return height;
    }

    /** Scales a group without rounding its logical dimensions, including when nested again. */
    public static CompositeDrawable scale(final Drawable drawable, final float factor) {
        requireSize(factor, factor);
        final float scaledWidth = logicalWidth(drawable) * factor;
        final float scaledHeight = logicalHeight(drawable) * factor;
        requireSize(scaledWidth, scaledHeight);
        if (drawable instanceof CompositeDrawable) {
            return ((CompositeDrawable) drawable).copyScaled(factor);
        }
        return new Builder().add(drawable).build(factor);
    }

    private CompositeDrawable copyScaled(final float factor) {
        final Entry[] children = new Entry[entries.length];
        for (int i = 0; i < children.length; i++) {
            final Entry entry = entries[i];
            children[i] = new Entry(copyChild(entry.drawable), scaledBounds(entry.bounds, factor));
        }
        final CompositeDrawable copy = new CompositeDrawable(width * factor, height * factor, children);
        copy.alpha = alpha;
        copy.colorFilter = colorFilter;
        copy.setState(getState().clone());
        copy.setLevel(getLevel());
        copy.setLayoutDirection(getLayoutDirection());
        if (!isVisible()) {
            copy.setVisible(false, false);
        }
        return copy;
    }

    private static RectF scaledBounds(final RectF rect, final float factor) {
        return new RectF(rect.left * factor, rect.top * factor, rect.right * factor, rect.bottom * factor);
    }

    private static Drawable copyChild(final Drawable source) {
        if (source instanceof CompositeDrawable) {
            return ((CompositeDrawable) source).copyScaled(1.0f);
        }
        final ConstantState state = source.getConstantState();
        if (source instanceof Animatable || state == null) {
            throw new IllegalArgumentException("Static icon children must provide ConstantState: " + source.getClass().getName());
        }
        final Drawable copy = state.newDrawable().mutate();
        copy.setLayoutDirection(source.getLayoutDirection());
        copy.setState(source.getState().clone());
        copy.setLevel(source.getLevel());
        copy.setVisible(source.isVisible(), false);
        copy.setAlpha(source.getAlpha());
        copy.setColorFilter(source.getColorFilter());
        return copy;
    }

    private static float logicalWidth(final Drawable drawable) {
        return drawable instanceof CompositeDrawable ? ((CompositeDrawable) drawable).width : drawable.getIntrinsicWidth();
    }

    private static float logicalHeight(final Drawable drawable) {
        return drawable instanceof CompositeDrawable ? ((CompositeDrawable) drawable).height : drawable.getIntrinsicHeight();
    }

    private static void requireSize(final float width, final float height) {
        if (width <= 0 || height <= 0 || !Float.isFinite(width) || !Float.isFinite(height)) {
            throw new IllegalArgumentException("Finite positive dimensions are required");
        }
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
            final float scaleX = bounds.width() / (float) intrinsicWidth;
            final float scaleY = bounds.height() / (float) intrinsicHeight;
            // Preserve fractional content inside its rounded-up allocation at intrinsic size.
            canvas.translate(bounds.left + (intrinsicWidth - width) * scaleX / 2,
                    bounds.top + (intrinsicHeight - height) * scaleY / 2);
            if (scaleX != 1 || scaleY != 1) {
                canvas.scale(scaleX, scaleY);
            }
            drawContent(canvas);
        } finally {
            canvas.restoreToCount(saved);
        }
    }

    private void drawContent(final Canvas canvas) {
        final int saved = canvas.save();
        try {
            canvas.clipRect(0, 0, width, height);
            for (final Entry entry : entries) {
                final int childSaved = canvas.save();
                try {
                    final Drawable child = entry.drawable;
                    final RectF target = entry.bounds;
                    if (target.left != 0 || target.top != 0) {
                        canvas.translate(target.left, target.top);
                    }
                    if (entry.scaleX != 1 || entry.scaleY != 1) {
                        canvas.scale(entry.scaleX, entry.scaleY);
                    }
                    if (child instanceof CompositeDrawable) {
                        ((CompositeDrawable) child).drawContent(canvas);
                    } else {
                        child.draw(canvas);
                    }
                } finally {
                    canvas.restoreToCount(childSaved);
                }
            }
        } finally {
            canvas.restoreToCount(saved);
        }
    }

    @Override
    public void setAlpha(final int alpha) {
        this.alpha = alpha;
        for (final Entry entry : entries) {
            entry.drawable.setAlpha(alpha);
        }
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable final ColorFilter colorFilter) {
        this.colorFilter = colorFilter;
        for (final Entry entry : entries) {
            entry.drawable.setColorFilter(colorFilter);
        }
        invalidateSelf();
    }

    @Nullable
    @Override
    public ColorFilter getColorFilter() {
        return colorFilter;
    }

    @Override
    public void setTintList(@Nullable final ColorStateList tint) {
        for (final Entry entry : entries) {
            entry.drawable.setTintList(tint);
        }
        invalidateSelf();
    }

    @Override
    public void setTintMode(@NonNull final PorterDuff.Mode tintMode) {
        for (final Entry entry : entries) {
            entry.drawable.setTintMode(tintMode);
        }
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public boolean isStateful() {
        for (final Entry entry : entries) {
            if (entry.drawable.isStateful()) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean onStateChange(final int[] state) {
        boolean changed = false;
        for (final Entry entry : entries) {
            changed |= entry.drawable.setState(state);
        }
        return changed;
    }

    @Override
    protected boolean onLevelChange(final int level) {
        boolean changed = false;
        for (final Entry entry : entries) {
            changed |= entry.drawable.setLevel(level);
        }
        return changed;
    }

    @Override
    public boolean setVisible(final boolean visible, final boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        for (final Entry entry : entries) {
            changed |= entry.drawable.setVisible(visible, restart);
        }
        return changed;
    }

    @Override
    public boolean onLayoutDirectionChanged(final int layoutDirection) {
        boolean changed = false;
        for (final Entry entry : entries) {
            changed |= entry.drawable.setLayoutDirection(layoutDirection);
        }
        return changed;
    }

    @Override
    public void jumpToCurrentState() {
        for (final Entry entry : entries) {
            entry.drawable.jumpToCurrentState();
        }
    }

    @Override
    public void invalidateDrawable(@NonNull final Drawable who) {
        invalidateSelf();
    }

    @Override
    public void scheduleDrawable(@NonNull final Drawable who, @NonNull final Runnable what, final long when) {
        scheduleSelf(what, when);
    }

    @Override
    public void unscheduleDrawable(@NonNull final Drawable who, @NonNull final Runnable what) {
        unscheduleSelf(what);
    }

    private static final class Entry {
        private final Drawable drawable;
        private final RectF bounds;
        private final float scaleX;
        private final float scaleY;

        private Entry(final Drawable drawable, final RectF bounds) {
            this.drawable = drawable;
            this.bounds = bounds;
            final boolean composite = drawable instanceof CompositeDrawable;
            final float sourceWidth = composite ? logicalWidth(drawable) : Math.max(1, drawable.getIntrinsicWidth());
            final float sourceHeight = composite ? logicalHeight(drawable) : Math.max(1, drawable.getIntrinsicHeight());
            scaleX = bounds.width() / sourceWidth;
            scaleY = bounds.height() / sourceHeight;
            if (!composite) {
                // Children have exclusive owners and static geometry; don't reset bounds on every draw.
                drawable.setBounds(0, 0, (int) sourceWidth, (int) sourceHeight);
            }
        }
    }

    /** Layout uses absolute LEFT/RIGHT gravity; explicit rectangles also allow negative crop offsets. */
    public static final class Builder {
        private final List<PendingEntry> entries = new ArrayList<>();
        private float width;
        private float height;
        private final boolean fixedSize;
        private boolean ownsChildren;
        private boolean built;

        public Builder() {
            fixedSize = false;
        }

        public Builder(final float width, final float height) {
            requireSize(width, height);
            this.width = width;
            this.height = height;
            fixedSize = true;
        }

        public Builder add(final Drawable drawable) {
            return add(drawable, Gravity.CENTER);
        }

        public Builder add(final Drawable drawable, final int gravity) {
            return add(drawable, gravity, logicalWidth(drawable), logicalHeight(drawable));
        }

        public Builder add(final Drawable drawable, final int gravity, final float width, final float height) {
            return add(drawable, gravity, width, height, false);
        }

        private Builder add(final Drawable drawable, final int gravity, final float width, final float height, final boolean owned) {
            requireSize(width, height);
            if ((gravity & Gravity.RELATIVE_LAYOUT_DIRECTION) != 0) {
                throw new IllegalArgumentException("Use absolute LEFT/RIGHT gravity");
            }
            return addEntry(drawable, new RectF(0, 0, width, height), gravity == 0 ? Gravity.CENTER : gravity, owned);
        }

        public Builder add(final Drawable drawable, final RectF bounds) {
            requireSize(bounds.width(), bounds.height());
            if (!Float.isFinite(bounds.left) || !Float.isFinite(bounds.top)) {
                throw new IllegalArgumentException("Finite child positions are required");
            }
            return addEntry(drawable, bounds, -1, false);
        }

        private Builder addEntry(final Drawable drawable, final RectF bounds, final int gravity, final boolean owned) {
            entries.add(new PendingEntry(drawable, bounds, gravity, owned));
            ownsChildren |= owned;
            if (!fixedSize) {
                width = Math.max(width, bounds.right);
                height = Math.max(height, bounds.bottom);
            }
            return this;
        }

        /**
         * Internal fast path for fresh icons created exclusively for this marker. Cached inputs must
         * use add(). Ownership transfers on build, after which this builder cannot be reused.
         */
        Builder addOwned(final Drawable drawable) {
            return addOwned(drawable, Gravity.CENTER);
        }

        Builder addOwned(final Drawable drawable, final int gravity) {
            return add(drawable, gravity, logicalWidth(drawable), logicalHeight(drawable), true);
        }

        Builder addOwned(final Drawable drawable, final int gravity, final float width, final float height) {
            return add(drawable, gravity, width, height, true);
        }

        public CompositeDrawable build() {
            return build(1.0f);
        }

        /** Copies children once and applies the final scale to their logical rectangles. */
        public CompositeDrawable build(final float scale) {
            requireSize(scale, scale);
            requireSize(width * scale, height * scale);
            if (built && ownsChildren) {
                throw new IllegalStateException("A builder with transferred children cannot be reused");
            }
            final Entry[] children = new Entry[entries.size()];
            for (int i = 0; i < children.length; i++) {
                final PendingEntry entry = entries.get(i);
                final RectF bounds = new RectF(entry.bounds);
                if (entry.gravity != -1) {
                    final int horizontal = entry.gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
                    final int vertical = entry.gravity & Gravity.VERTICAL_GRAVITY_MASK;
                    final float left = horizontal == Gravity.RIGHT ? width - bounds.width()
                            : horizontal == Gravity.CENTER_HORIZONTAL ? (width - bounds.width()) / 2 : 0;
                    final float top = vertical == Gravity.BOTTOM ? height - bounds.height()
                            : vertical == Gravity.CENTER_VERTICAL ? (height - bounds.height()) / 2 : 0;
                    bounds.offsetTo(left, top);
                }
                final Drawable child;
                if (entry.owned) {
                    if (entry.drawable.getCallback() != null || entry.drawable instanceof Animatable
                            || entry.drawable.getConstantState() == null && !(entry.drawable instanceof CompositeDrawable)) {
                        throw new IllegalArgumentException("Transferred icons must be static, copyable, and unowned");
                    }
                    child = entry.drawable.mutate();
                } else {
                    child = copyChild(entry.drawable);
                }
                children[i] = new Entry(child, scaledBounds(bounds, scale));
            }
            final CompositeDrawable result = new CompositeDrawable(width * scale, height * scale, children);
            built = true;
            return result;
        }

        private static final class PendingEntry {
            private final Drawable drawable;
            private final RectF bounds;
            private final int gravity;
            private final boolean owned;

            private PendingEntry(final Drawable drawable, final RectF bounds, final int gravity, final boolean owned) {
                this.drawable = drawable;
                this.bounds = new RectF(bounds);
                this.gravity = gravity;
                this.owned = owned;
            }
        }
    }
}
