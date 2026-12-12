package cgeo.geocaching.ui.dialog;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.Keyboard;
import cgeo.geocaching.databinding.RenameParentDialogBinding;
import cgeo.geocaching.ui.ViewUtils;
import cgeo.geocaching.utils.LocalizationUtils;

import android.app.Activity;
import android.view.LayoutInflater;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Selects an existing parent and confirms renaming its hierarchy. */
public final class RenameParentDialog {

    private RenameParentDialog() {
        // utility class
    }

    public static void show(final Activity activity, @StringRes final int title, final List<String> parents,
            @Nullable final String initialParent, final BiConsumer<String, String> onRename) {
        final List<String> choices = new ArrayList<>(parents);
        choices.removeIf(String::isEmpty);
        if (choices.isEmpty()) {
            return;
        }
        final String parent = choices.contains(initialParent) ? initialParent : choices.get(0);
        final RenameParentDialogBinding binding = RenameParentDialogBinding.inflate(LayoutInflater.from(activity));
        binding.parentView.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, choices));
        binding.parentView.setText(parent, false);
        binding.nameView.setText(parent);
        final SimpleDialog dialog = SimpleDialog.of(activity).setTitle(title).setCustomView(binding);
        final Runnable updateButton = () -> {
            if (dialog.getDialog() != null) {
                final String name = ViewUtils.getEditableText(binding.nameView.getText());
                dialog.getDialog().getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!name.isEmpty() && !binding.parentView.getText().toString().equals(name));
            }
        };
        binding.parentView.addTextChangedListener(ViewUtils.createSimpleWatcher(text -> {
            binding.nameView.setText(text);
            updateButton.run();
        }));
        binding.nameView.addTextChangedListener(ViewUtils.createSimpleWatcher(text -> updateButton.run()));
        Keyboard.show(activity, binding.nameView);
        dialog.confirm(() -> {
            final String from = binding.parentView.getText().toString();
            final String to = InputWithParentDialog.composeWithParent("", ViewUtils.getEditableText(binding.nameView.getText()));
            if (!from.equals(to)) {
                SimpleDialog.of(activity).setTitle(title)
                        .setMessage(R.string.list_confirm_rename, from, to, to.isEmpty() ? LocalizationUtils.getString(R.string.list_confirm_no_hierarchy) : "")
                        .confirm(() -> onRename.accept(from, to));
            }
        });
        updateButton.run();
    }
}
