package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared modal permission explanation. Only unsolicited prompts guard touches. */
public class OriGramPermissionSheet extends BottomSheet {
    private static final long AUTOMATIC_TOUCH_GUARD_MS = 1500L;
    private final boolean automatic;
    private final Runnable positiveAction;
    private final Runnable negativeAction;
    private long unlockAt;
    private boolean shown;
    private boolean accepted;
    private boolean completed;

    public OriGramPermissionSheet(Context context, Theme.ResourcesProvider resources,
                                  int iconRes, CharSequence title, CharSequence message,
                                  String positive, String negative, boolean automatic,
                                  Runnable onPositive, Runnable onNegative) {
        super(context, true, resources);
        this.automatic = automatic;
        positiveAction = onPositive;
        negativeAction = onNegative;

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(16));

        ImageView icon = OriGramUpdateSheet.createSheetIcon(context, resources, iconRes);
        content.addView(icon, LayoutHelper.createLinear(60, 60, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 12));

        if (!TextUtils.isEmpty(title)) {
            TextView heading = new TextView(context);
            heading.setText(title);
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            heading.setTypeface(AndroidUtilities.bold());
            heading.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
            heading.setGravity(Gravity.CENTER);
            content.addView(heading, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 0, 0, 8));
        }

        TextView description = new TextView(context);
        description.setText(message);
        description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        description.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
        description.setGravity(Gravity.CENTER);
        content.addView(description, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 0, 0, 16));

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        if (!TextUtils.isEmpty(negative)) {
            TextView cancel = OriGramUpdateSheet.createActionButton(context, resources, negative, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMarginEnd(dp(8));
            actions.addView(cancel, lp);
            cancel.setOnClickListener(v -> {
                if (!guardActive()) dismiss();
            });
        }
        TextView confirm = OriGramUpdateSheet.createActionButton(context, resources, positive, true);
        actions.addView(confirm, new LinearLayout.LayoutParams(0, dp(48), 1f));
        confirm.setOnClickListener(v -> {
            if (guardActive() || completed || accepted) return;
            accepted = true;
            dismiss();
        });
        content.addView(actions, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        setCustomView(content);
        setApplyTopPadding(false);
        setApplyBottomPadding(true);
        setOriGramDragHandle(true);
        setOriGramPredictiveBackRequested(true);
        setOriGramModalHostRequested(false);
        Activity activity = AndroidUtilities.findActivity(context);
        if (activity != null) setOriGramActivityBackOwner(activity);
    }

    /** Map the old Lottie permission artwork to the existing monochrome icon set. */
    public static int iconForAnimation(int animationId) {
        if (animationId == R.raw.permission_request_contacts) return R.drawable.msg_contacts;
        if (animationId == R.raw.permission_request_camera) return R.drawable.outline_attach_camera_24;
        if (animationId == R.raw.permission_request_microphone) return R.drawable.input_mic;
        if (animationId == R.raw.permission_request_location) return R.drawable.filled_access_location;
        if (animationId == R.raw.permission_request_folder) return R.drawable.msg_folders;
        if (animationId == R.raw.permission_request_apk) return R.drawable.msg_view_file;
        return R.drawable.msg_notifications;
    }

    private boolean guardActive() {
        return automatic && SystemClock.uptimeMillis() < unlockAt;
    }

    @Override
    public void show() {
        if (!AndroidUtilities.isSafeToShow(getContext())) return;
        shown = true;
        unlockAt = automatic ? SystemClock.uptimeMillis() + AUTOMATIC_TOUCH_GUARD_MS : 0L;
        super.show();
        if (automatic) unlockAt = SystemClock.uptimeMillis() + AUTOMATIC_TOUCH_GUARD_MS;
    }

    @Override
    public boolean wantsOriGramInteractiveBackground() {
        return false;
    }

    @Override
    public void onBackPressed() {
        // System Back remains usable even during the automatic touch guard.
        dismiss();
    }

    @Override
    protected boolean canDismissWithSwipe() {
        return !guardActive() && super.canDismissWithSwipe();
    }

    @Override
    protected boolean canDismissWithTouchOutside() {
        return !guardActive() && super.canDismissWithTouchOutside();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        // Reject the whole gesture if it started before the unlock deadline.
        if (automatic && event.getDownTime() < unlockAt) return true;
        return super.dispatchTouchEvent(event);
    }

    @Override
    public void dismissInternal() {
        boolean notify = shown && !completed;
        if (notify) completed = true;
        super.dismissInternal();
        if (notify) {
            Runnable action = accepted ? positiveAction : negativeAction;
            if (action != null) action.run();
        }
    }
}
