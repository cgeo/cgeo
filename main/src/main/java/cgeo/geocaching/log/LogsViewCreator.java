package cgeo.geocaching.log;

import cgeo.geocaching.ImageGalleryActivity;
import cgeo.geocaching.R;
import cgeo.geocaching.activity.AbstractActionBarActivity;
import cgeo.geocaching.activity.TabbedViewPagerFragment;
import cgeo.geocaching.databinding.LogsItemBinding;
import cgeo.geocaching.databinding.LogsPageBinding;
import cgeo.geocaching.enumerations.LoadFlags;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.network.SmileyImage;
import cgeo.geocaching.storage.DataStore;
import cgeo.geocaching.ui.AnchorAwareLinkMovementMethod;
import cgeo.geocaching.ui.DecryptTextClickListener;
import cgeo.geocaching.ui.TextParam;
import cgeo.geocaching.ui.dialog.ContextMenuDialog;
import cgeo.geocaching.ui.dialog.SimpleDialog;
import cgeo.geocaching.utils.ClipboardUtils;
import cgeo.geocaching.utils.Formatter;
import cgeo.geocaching.utils.LocalizationUtils;
import cgeo.geocaching.utils.OfflineTranslateUtils;
import cgeo.geocaching.utils.ShareUtils;
import cgeo.geocaching.utils.TextUtils;
import cgeo.geocaching.utils.TranslationUtils;
import cgeo.geocaching.utils.html.HtmlUtils;
import cgeo.geocaching.utils.html.UnknownTagsHandler;
import cgeo.geocaching.utils.offlinetranslate.TranslateAccessor;

import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.text.HtmlCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

public abstract class LogsViewCreator extends TabbedViewPagerFragment<LogsPageBinding> {
    /** per-log (temporary) translation status, keyed by log instance so each log toggles independently */
    private final Map<LogEntry, OfflineTranslateUtils.Status> translationStatusByLog = new IdentityHashMap<>();
    private final Map<LogEntry, Boolean> expandedByLog = new IdentityHashMap<>();

    /** lazily created, reused for the lifetime of the activity to avoid stacking up progress dialogs on repeated log deletions */
    private LogActivityHelper logActivityHelper;

    private OfflineTranslateUtils.Status getTranslationStatus(final LogEntry log) {
        return translationStatusByLog.computeIfAbsent(log, l -> new OfflineTranslateUtils.Status());
    }

    private LogActivityHelper getLogActivityHelper(final AbstractActionBarActivity activity) {
        if (logActivityHelper == null) {
            logActivityHelper = new LogActivityHelper(activity);
        }
        return logActivityHelper;
    }

    @Override
    public LogsPageBinding createView(@NonNull final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
        return LogsPageBinding.inflate(inflater, container, false);
    }

    class LogEntryAdapter extends RecyclerView.Adapter<LogViewHolder> {

        private final List<LogEntry> data;

        LogEntryAdapter(final List<LogEntry> data) {
            this.data = data;
        }

        @NonNull
        @Override
        public LogViewHolder onCreateViewHolder(final @NonNull ViewGroup parent, final int viewType) {
            return new LogViewHolder(LogsItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(final @NonNull LogViewHolder holder, final int position) {
            final LogEntry log = data.get(position);
            fillViewHolder(holder, log);
        }

        @Override
        public int getItemCount() {
            return data != null ? data.size() : 0;
        }

        public void addHeaderView() {

        }

        public void removeHeaderView() {

        }

    }

    @Override
    public void setContent() {
        if (!isValid()) {
            return;
        }
        binding.getRoot().setVisibility(View.VISIBLE);

        addHeaderView();
        binding.logsItems.setLayoutManager(new LinearLayoutManager(getContext()) {
            @Override
            public boolean onRequestChildFocus(@NonNull final RecyclerView parent, @NonNull final RecyclerView.State state,
                    @NonNull final View child, @Nullable final View focused) {
                // Selectable log text needs focus on touch-down, but must not move the log into view.
                // Keep the default scrolling behavior for keyboard navigation.
                return parent.isInTouchMode() || super.onRequestChildFocus(parent, state, child, focused);
            }
        });
        binding.logsItems.setAdapter(new LogEntryAdapter(getLogs()));
        // @todo binding.logsItems.setOnScrollListener(new FastScrollListener(binding.logsItems));
    }

    protected void fillViewHolder(final @NonNull LogViewHolder holder, final LogEntry log) {
        if (log.date > 0) {
            holder.binding.added.setText(Formatter.formatShortDateVerbally(log.date));
            holder.binding.added.setVisibility(View.VISIBLE);
        } else {
            holder.binding.added.setVisibility(View.GONE);
        }

        holder.binding.type.setText(log.logType.getL10n());
        final int logTypeMarker;
        if (log.favorite && null == log.serviceLogId && LogType.FOUND_IT == log.logType) {
            logTypeMarker = R.drawable.marker_found_fp_offline;
        } else if (log.favorite && null != log.serviceLogId) {
            logTypeMarker = R.drawable.marker_found_fp;
        } else {
            logTypeMarker = log.logType.getLogOverlay();
        }
        holder.binding.type.setCompoundDrawablesWithIntrinsicBounds(logTypeMarker, 0, 0, 0);
        holder.binding.type.setCompoundDrawablePadding(4);

        holder.binding.author.setText(StringEscapeUtils.unescapeHtml4(log.author));

        fillCountOrLocation(holder, log);

        // collapse/expand listener, store state in map to avoid losing it when scrolling
        holder.binding.log.setOnCollapseListener(v -> expandedByLog.put(log, true));

        final boolean expanded = Boolean.TRUE.equals(expandedByLog.getOrDefault(log, Boolean.FALSE));
        holder.binding.log.setExpanded(expanded);

        // log text, avoid parsing HTML if not necessary
        if (TextUtils.containsHtml(log.log)) {
            final UnknownTagsHandler unknownTagsHandler = new UnknownTagsHandler();
            holder.binding.log.setText(
                    TextUtils.trimSpanned(
                            HtmlUtils.fromHtmlWithLists(
                                    log.getDisplayText(),
                                    new SmileyImage(getGeocode(), holder.binding.log),
                                    unknownTagsHandler)),
                    TextView.BufferType.SPANNABLE);
        } else {
            holder.binding.log.setText(log.log, TextView.BufferType.SPANNABLE);
        }

        // images
        if (log.hasLogImages()) {
            holder.binding.logImages.setText(log.getImageTitles());
            holder.binding.logImages.setVisibility(View.VISIBLE);
            holder.binding.logImages.setOnClickListener(v -> ImageGalleryActivity.startActivity(getActivity(), getGeocode(), new ArrayList<>(log.logImages)));
        } else {
            holder.binding.logImages.setVisibility(View.GONE);
        }

        holder.binding.logTranslateHint.setVisibility(View.GONE);

        // colored marker
        final int marker = log.logType.markerId;
        if (marker != 0) {
            holder.binding.logMark.setVisibility(View.VISIBLE);
            holder.binding.logMark.setImageResource(marker);
        } else {
            holder.binding.logMark.setVisibility(View.GONE);
        }

        holder.binding.author.setOnClickListener(createUserActionsListener(log));
        holder.binding.log.setMovementMethod(AnchorAwareLinkMovementMethod.getInstance());

        final View.OnClickListener logContextMenuClickListener = createOnLogClickListener(holder, log);

        holder.binding.log.setOnClickListener(logContextMenuClickListener);
        holder.binding.detailBox.setOnClickListener(logContextMenuClickListener);
    }

    protected View.OnClickListener createOnLogClickListener(final LogViewHolder holder, final LogEntry log) {
        return v -> {
            final AbstractActionBarActivity activity = (AbstractActionBarActivity) getActivity();
            final String author = StringEscapeUtils.unescapeHtml4(log.author);
            final String title = LocalizationUtils.getString(R.string.cache_log_menu_popup_title, author);

            final ContextMenuDialog ctxMenu = new ContextMenuDialog(activity).setTitle(title);

            //Decrypt/encrypt
            ctxMenu.addItem(R.string.cache_log_menu_decrypt, R.drawable.ic_menu_rot13, new DecryptTextClickListener(holder.binding.log));

            //Edit/Delete Log Entry
            if (!StringUtils.isBlank(getGeocode())) {
                final Geocache cache = DataStore.loadCache(getGeocode(), LoadFlags.LOAD_CACHE_OR_DB);
                if (LogUtils.canEditLog(cache, log)) {
                    ctxMenu.addItem(R.string.cache_log_menu_edit, R.drawable.ic_menu_edit,
                        it -> LogUtils.startEditLog(activity, cache, log));
                }
                if (LogUtils.canDeleteLog(cache, log)) {
                    ctxMenu.addItem(R.string.cache_log_menu_delete, R.drawable.ic_menu_delete,
                        it -> getLogActivityHelper(activity)
                            .setLogResultConsumer((type, result) -> {
                                if (!result.isOk()) {
                                    SimpleDialog.of(activity)
                                        .setTitle(R.string.info_log_delete_failed)
                                        .setMessage(TextParam.id(R.string.info_log_delete_failed_simple_reason))
                                        .show();
                                }
                            })
                            .deleteLog(cache, log));
                }

            }

            // expand/collapse
            if (holder.binding.log.isCollapsible()) {
                ctxMenu.addItem(holder.binding.log.isCollapsed() ? R.string.menu_expand_log : R.string.menu_collapse_log,
                        holder.binding.log.isCollapsed() ? R.drawable.expand_less : R.drawable.expand_more,
                        it -> {
                            final boolean expand = holder.binding.log.isCollapsed();
                            holder.binding.log.setCollapse(!expand);
                            expandedByLog.put(log, expand);
                        });
            }

            //Copy to clipboard
            ctxMenu.addItem(LocalizationUtils.getString(R.string.copy_to_clipboard), R.drawable.ic_menu_copy, i -> {
                ClipboardUtils.copyToClipboard(holder.binding.log.getText().toString());
                    activity.showToast(LocalizationUtils.getString(R.string.clipboard_copy_ok));
            });

            // translation
            if (TranslationUtils.isEnabled()) {
                ctxMenu.addItem(TranslationUtils.getTranslationLabel().toString(), R.drawable.ic_menu_translate, it ->
                    TranslationUtils.translate(activity, TranslationUtils.prepareForTranslation(log.log)));
            }
            if (OfflineTranslateUtils.isTargetLanguageValid() && !TranslateAccessor.get().getSupportedLanguages().isEmpty()) {
                ctxMenu.addItem(R.string.translator_tooltip, R.drawable.ic_menu_translate, it -> {
                    final OfflineTranslateUtils.Status translationStatus = getTranslationStatus(log);
                    if (translationStatus.isTranslated()) {
                        translationStatus.setNotTranslated();
                        holder.binding.logTranslateHint.setVisibility(View.GONE);
                        fillViewHolder(holder, log);
                    } else {
                        final String logText = HtmlUtils.extractText(log.log);
                        translationStatus.startTranslation(1, null, null);
                        OfflineTranslateUtils.translateTextAutoDetectLng(getActivity(), translationStatus, logText,
                                unsupportedLng -> Toast.makeText(getContext(), LocalizationUtils.getString(R.string.translator_language_unsupported, unsupportedLng), Toast.LENGTH_LONG).show(),
                                downloadingModel -> Toast.makeText(getContext(), R.string.translator_model_download_notification, Toast.LENGTH_SHORT).show(),
                                translator -> {
                                    if (null == translator) {
                                        Toast.makeText(getContext(), LocalizationUtils.getString(R.string.translator_translation_initerror), Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    OfflineTranslateUtils.translateParagraph(translator, translationStatus, logText, translated -> {
                                                holder.binding.log.setText(translated);
                                                holder.binding.logTranslateNote.setText(new SpannableStringBuilder(LocalizationUtils.getString(R.string.translator_translation_success, new OfflineTranslateUtils.Language(translator.getSourceLanguage()))));
                                                holder.binding.logTranslateButton.setOnClickListener(v1 -> {
                                                    translationStatus.setNotTranslated();
                                                    holder.binding.logTranslateHint.setVisibility(View.GONE);
                                                    fillViewHolder(holder, log);
                                                });
                                                holder.binding.logTranslateHint.setVisibility(View.VISIBLE);
                                            },
                                            e -> Toast.makeText(getContext(), LocalizationUtils.getString(R.string.translator_translation_error, e.getMessage()), Toast.LENGTH_LONG).show());
                                });
                    }
                });
            }

            // share
            ctxMenu.addItem(R.string.context_share_as_text, R.drawable.ic_menu_share, it ->
                    ShareUtils.sharePlainText(activity, holder.binding.log.getText().toString()));

            // subclass specific entries
            extendContextMenu(ctxMenu, log).show();
        };

    }

    /**
     * for subclasses to overwrite and add own entries
     */
    protected ContextMenuDialog extendContextMenu(final ContextMenuDialog ctxMenu, final LogEntry log) {
        return ctxMenu;
    }

    protected abstract View.OnClickListener createUserActionsListener(LogEntry log);

    protected abstract String getGeocode();

    protected abstract List<LogEntry> getLogs();

    protected abstract void addHeaderView();

    protected abstract void fillCountOrLocation(LogViewHolder holder, LogEntry log);

    protected abstract boolean isValid();


}
