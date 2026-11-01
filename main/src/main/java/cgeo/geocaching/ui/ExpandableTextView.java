package cgeo.geocaching.ui;

import cgeo.geocaching.R;
import cgeo.geocaching.settings.Settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class ExpandableTextView extends androidx.appcompat.widget.AppCompatTextView {
    private boolean isCollapsible = false;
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
        post(() -> {
            final int lineLimit = Settings.getLogLineLimit();
            final int lineCount = getLineCount();
            isCollapsible = lineLimit > 0 && lineCount > lineLimit;
            setCollapse(isCollapsible && !wasExpanded);
        });
    }

    public boolean isCollapsible() {
        return isCollapsible;
    }

    public boolean isCollapsed() {
        return (getMaxLines() != Integer.MAX_VALUE);
    }

    public void setCollapse(final boolean collapse) {
        final int lineLimit = Settings.getLogLineLimit();
        setMaxLines(collapse && lineLimit > 0 ? lineLimit : Integer.MAX_VALUE);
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
