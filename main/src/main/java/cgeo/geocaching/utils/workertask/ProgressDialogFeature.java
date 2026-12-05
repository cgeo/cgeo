package cgeo.geocaching.utils.workertask;

import cgeo.geocaching.activity.Progress;
import cgeo.geocaching.utils.Log;

import androidx.activity.ComponentActivity;

import java.util.function.Function;

/** Feature to surround execution of a worker task visually with a progress dialog */
public class ProgressDialogFeature<P> implements WorkerTask.TaskFeature<Object, P, Object> {

    private final ComponentActivity activity;

    private String title = null;
    private String initialMessage = "…";
    private boolean allowCancel = false;
    private boolean allowCloseWithoutCancel = false;
    private boolean indeterminate = true;

    private Function<P, String> messageMapper = p -> p == null ? null : p.toString();

    private static final int DEFAULT_MAX_VALUE = 100;

    private Function<P, Integer> maxMapper = p -> DEFAULT_MAX_VALUE;
    private Function<P, Integer> progressMapper = null;
    private int currentMax = DEFAULT_MAX_VALUE;

    private ProgressDialogFeature(final ComponentActivity activity) {
        this.activity = activity;
    }

    public static <P> ProgressDialogFeature<P> of(final ComponentActivity activity) {
        return new ProgressDialogFeature<>(activity);
    }

    public ProgressDialogFeature<P> setTitle(final String title) {
        this.title = title;
        return this;
    }

    public ProgressDialogFeature<P> setInitialMessage(final String initialMessage) {
        this.initialMessage = initialMessage;
        return this;
    }

    public ProgressDialogFeature<P> setAllowCancel(final boolean allowCancel) {
        this.allowCancel = allowCancel;
        return this;
    }

    public ProgressDialogFeature<P> setAllowCloseWithoutCancel(final boolean allowCloseWithoutCancel) {
        this.allowCloseWithoutCancel = allowCloseWithoutCancel;
        return this;
    }

    public ProgressDialogFeature<P> setMessageMapper(final Function<P, String> messageMapper) {
        if (messageMapper != null) {
            this.messageMapper = messageMapper;
        }
        return this;
    }

    public ProgressDialogFeature<P> setProgressIndeterminate() {
        this.indeterminate = true;
        return this;
    }

    /** Sets progress parameters, the maximum value is derived from the progress, e.g. the number of items to process */
    public ProgressDialogFeature<P> setProgressParameter(final Function<P, Integer> maxMapper, final Function<P, Integer> progressMapper) {
        this.indeterminate = false;
        this.maxMapper = maxMapper;
        this.progressMapper = progressMapper;
        return this;
    }

    @Override
    public void accept(final WorkerTask<?, ? extends P, ?> task) {

        final Progress[] progressStore = new Progress[1];

        task.observe(activity, event -> {
            Log.d("WORKERTASK:PROGRESSDIALOG (progress = " + (progressStore[0] != null) + ": received " + event);

            switch (event.type) {
                case STARTED:
                    if (progressStore[0] == null) {
                        progressStore[0] = createAndShowProgress(task::cancel);
                    }
                    break;
                case PROGRESS:
                    if (progressStore[0] == null) {
                        progressStore[0] = createAndShowProgress(task::cancel);
                    }
                    setProgress(progressStore[0], event.progress);
                    break;
                default:
                    cancelProgress(progressStore[0]);
                    progressStore[0] = null;
                    break;
            }
        });
    }

    private Progress createAndShowProgress(final Runnable taskCancelAction) {
        final Progress progress = new Progress();
        if (allowCancel) {
            progress.setOnCancelListener((dialog, which) -> {
                if (allowCloseWithoutCancel) {
                    taskCancelAction.run();
                }
            });
        }
        if (allowCloseWithoutCancel) {
            progress.setOnCloseListener((dialog, which) -> dialog.dismiss());
        }
        progress.setOnDismissListener(d -> {
            if (!allowCloseWithoutCancel) {
                taskCancelAction.run();
            }
        });


        progress.show(activity, title == null ? "" : title, initialMessage == null ? "" : initialMessage, indeterminate, null);
        if (!indeterminate) {
            // start each dialog with the default maximum, not with the one of a previous run
            // the actual maximum is only known with the first progress event, see setProgress
            currentMax = DEFAULT_MAX_VALUE;
            progress.setMaxProgressAndReset(currentMax);
        }

        return progress;
    }

    private void setProgress(final Progress progress, final P message) {
        if (progress == null) {
            return;
        }
        progress.setMessage(messageMapper.apply(message));
        if (!indeterminate && progressMapper != null) {
            final int maxValue = getMaxValue(message);
            if (maxValue != currentMax) {
                currentMax = maxValue;
                progress.setMaxProgressAndReset(currentMax);
            }
            final Integer progressValue = progressMapper.apply(message);
            if (progressValue != null) {
                progress.setProgress(Math.min(currentMax, Math.max(0, progressValue)));
            }
        }
    }

    /**
     * Returns the maximum value for the given progress, or the last known maximum if it can't be determined (yet).
     * A maximum of 0 or less (e.g. no items to process) is ignored, as the dialog can't show a percentage for it.
     */
    private int getMaxValue(final P message) {
        if (message == null) {
            return currentMax;
        }
        final Integer maxValue = maxMapper.apply(message);
        return maxValue != null && maxValue > 0 ? maxValue : currentMax;
    }

    private void cancelProgress(final Progress progress) {
        if (progress != null && progress.isShowing()) {
            progress.dismiss();
        }
    }

}
