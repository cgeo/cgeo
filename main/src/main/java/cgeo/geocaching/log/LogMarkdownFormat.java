package cgeo.geocaching.log;

import cgeo.geocaching.R;

import android.text.Editable;
import android.widget.EditText;

/** Markdown snippets available when composing a log. */
enum LogMarkdownFormat {
    HEADER_1(R.string.log_format_header_1, "# ", " #", true),
    HEADER_2(R.string.log_format_header_2, "## ", " ##", true),
    HEADER_3(R.string.log_format_header_3, "### ", " ###", true),
    ITALIC(R.string.log_format_italic, "*", "*", false),
    BOLD(R.string.log_format_bold, "**", "**", false),
    QUOTE(R.string.log_format_quote, "> ", "", true),
    LINK(R.string.log_format_link, "[text](URL)", "", false),
    RULE(R.string.log_format_rule, "---", "", true),
    UNORDERED_LIST(R.string.log_format_unordered_list, "* ", "", true),
    ORDERED_LIST(R.string.log_format_ordered_list, "1. ", "", true);

    final int label;
    private final String prefix;
    private final String suffix;
    private final boolean block;

    LogMarkdownFormat(final int label, final String prefix, final String suffix, final boolean block) {
        this.label = label;
        this.prefix = prefix;
        this.suffix = suffix;
        this.block = block;
    }

    void insert(final EditText log) {
        final Editable text = log.getText();
        final int start = Math.max(0, Math.min(log.getSelectionStart(), log.getSelectionEnd()));
        final int end = Math.max(start, Math.max(log.getSelectionStart(), log.getSelectionEnd()));
        final String selected = this == RULE ? "" : text.subSequence(start, end).toString();
        String leading = block && start > 0 && text.charAt(start - 1) != '\n' ? "\n" : "";
        // A rule directly below paragraph text would turn that paragraph into a heading.
        if (this == RULE && start > 0 && (text.charAt(start - 1) != '\n' || start > 1 && text.charAt(start - 2) != '\n')) {
            leading += "\n";
        }
        final String trailing = block && (end == text.length() || text.charAt(end) != '\n') ? "\n" : "";
        final String closing = this == LINK ? String.format(java.util.Locale.ROOT, suffix, log.getContext().getString(R.string.log_format_link_title)) : suffix;
        text.replace(start, end, leading + prefix + selected + closing + trailing);
        final int contentStart = start + leading.length() + prefix.length();
        if (this == RULE) {
            log.setSelection(contentStart + selected.length() + closing.length() + trailing.length());
        } else {
            log.setSelection(contentStart, contentStart + selected.length());
        }
    }
}
