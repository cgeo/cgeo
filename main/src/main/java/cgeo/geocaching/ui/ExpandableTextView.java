package cgeo.geocaching.ui;

import cgeo.geocaching.R;
import cgeo.geocaching.settings.Settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class ExpandableTextView extends androidx.appcompat.widget.AppCompatTextView {
    private boolean isCollapsible = false;
    /** null until the collapsibility of the current text has been decided in onMeasure */
    private Boolean isCollapsed = null;
    private boolean wasExpanded = false;
    private View.OnClickListener stackedOnClickListener = null;
    private View.OnClickListener collapseListener = null;

    public ExpandableTextView(final Context context) {
        this(context, null);
    }

    public ExpandableTextView(final Context context, final AttributeSet attrs) {
        this(context, attrs, android.R.attr.textViewStyle);
    }

    public ExpandableTextView(final Context context, final AttributeSet attrs, final int defStyle) {
        super(context, attrs, defStyle);
        setMaxLines(Integer.MAX_VALUE);
        super.setOnClickListener(v -> {
            if (isCollapsed()) {
                setCollapse(false);
                if (collapseListener != null) {
                    collapseListener.onClick(this);
                }
            } else if (stackedOnClickListener != null) {
                stackedOnClickListener.onClick(this);
            }
        });
    }

    @Override
    protected void onTextChanged(final CharSequence text, final int start, final int lengthBefore, final int lengthAfter) {
        // apply the final line limit before the first measure, so the item height does not change after layout
        final int initialLimit = Settings.getLogLineLimit();
        setMaxLines(!wasExpanded && initialLimit > 0 ? initialLimit : Integer.MAX_VALUE);
        // collapsibility of the new text is unknown until the next measure
        if (getCompoundDrawables()[3] != null) {
            setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
        }
        isCollapsible = false;
        isCollapsed = null;
    }

    @Override
    protected void onMeasure(final int widthMeasureSpec, final int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (isCollapsed != null || getLayout() == null) {
            return;
        }
        // decide collapsibility within the first measure pass, so the "more" drawable is part of the first layout
        final int lineLimit = Settings.getLogLineLimit();
        isCollapsible = lineLimit > 0 && getLineCount() > lineLimit;
        if (isCollapsible && !wasExpanded) {
            setCollapse(true);
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        } else {
            isCollapsed = false;
        }
    }

    public boolean isCollapsible() {
        return isCollapsible;
    }

    public boolean isCollapsed() {
        return Boolean.TRUE.equals(isCollapsed);
    }

    public void setCollapse(final boolean collapse) {
        final int lineLimit = Settings.getLogLineLimit();
        final boolean collapsed = collapse && lineLimit > 0;
        isCollapsed = collapsed;
        setMaxLines(collapsed ? lineLimit : Integer.MAX_VALUE);
        setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, collapse ? R.drawable.ic_menu_more : 0);
        if (!collapse) {
            setExpanded(true);
        }
    }

    public void setExpanded(final boolean expanded) {
        this.wasExpanded = expanded;
    }

    public void setOnCollapseListener(@Nullable final OnClickListener l) {
        collapseListener = l;
    }

    @Override
    public void setOnClickListener(@Nullable final OnClickListener l) {
        stackedOnClickListener = l;
    }
}
