package cgeo.geocaching;

import cgeo.geocaching.activity.AbstractActivity;
import cgeo.geocaching.databinding.ActivityCrashBinding;
import cgeo.geocaching.utils.DebugUtils;

import android.os.Bundle;
import android.view.View;
import android.view.Window;

public class CrashActivity extends AbstractActivity {

    public static final String EXTRA_ERROR = "Error";
    public static final String EXTRA_CGEO_INVOLVED = "CgeoInvolved";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // window without actionbar for a cleaner look
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE);
        setTheme(R.style.NoActionbarTheme);

        final ActivityCrashBinding binding = ActivityCrashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        final String error = getIntent().getStringExtra(EXTRA_ERROR);
        binding.crashMessage.setText(error);

        // do not offer reporting for errors which are not related to c:geo code
        final boolean cgeoInvolved = getIntent().getBooleanExtra(EXTRA_CGEO_INVOLVED, true);
        binding.crashExternalHint.setVisibility(cgeoInvolved ? View.GONE : View.VISIBLE);
        if (cgeoInvolved) {
            binding.reportButton.setOnClickListener(v -> DebugUtils.askUserToReportProblem(CrashActivity.this, error, false));
        } else {
            binding.reportButton.setText(R.string.close);
            // also finishes activities below this one, which may get restored after the crash
            binding.reportButton.setOnClickListener(v -> finishAffinity());
        }
    }
}
