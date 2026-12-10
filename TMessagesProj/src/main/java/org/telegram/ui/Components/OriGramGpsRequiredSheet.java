package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

/** A secondary sheet: keeps the location picker or auto-theme sheet underneath. */
public final class OriGramGpsRequiredSheet {
    private OriGramGpsRequiredSheet() {}

    public static void show(Activity activity, Theme.ResourcesProvider resources, Runnable enableAction) {
        if (activity == null || activity.isFinishing()) return;

        BottomSheet.Builder builder = new BottomSheet.Builder(activity, false, resources);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(16));

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.msg_current_location);
        icon.setColorFilter(Theme.getColor(Theme.key_dialogTextGray2, resources), PorterDuff.Mode.SRC_IN);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(dp(12), dp(12), dp(12), dp(12));
        icon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(icon, LayoutHelper.createLinear(60, 60, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 10));

        TextView message = new TextView(activity);
        message.setText(getString(R.string.GpsDisabledAlertText));
        message.setTextSize(16);
        message.setGravity(Gravity.CENTER);
        message.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
        panel.addView(message, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 16));

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
        panel.addView(actions, LayoutHelper.createLinear(-1, -2));

        TextView cancel = button(activity, resources, getString(R.string.Cancel), false);
        TextView enable = button(activity, resources, getString(R.string.ConnectingToProxyEnable), true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1);
        right.leftMargin = dp(8);
        actions.addView(enable, right);

        builder.setCustomView(panel);
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(true);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        cancel.setOnClickListener(v -> sheet.dismiss());
        enable.setOnClickListener(v -> {
            sheet.dismiss();
            if (enableAction != null) {
                enableAction.run();
            } else {
                try {
                    activity.startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        });
        sheet.show();
    }

    private static TextView button(Activity activity, Theme.ResourcesProvider resources, CharSequence label, boolean accent) {
        TextView view = new TextView(activity);
        view.setText(label);
        view.setTextSize(15);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(dp(48));
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        int normal = Theme.getColor(accent ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundWhite, resources);
        if (!accent && normal == Theme.getColor(Theme.key_dialogBackground, resources)) {
            normal = Theme.getColor(Theme.key_windowBackgroundGray, resources);
        }
        int pressed = Theme.getColor(accent ? Theme.key_featuredStickers_addButtonPressed : Theme.key_listSelector, resources);
        view.setTextColor(Theme.getColor(accent ? Theme.key_featuredStickers_buttonText : Theme.key_dialogTextBlack, resources));
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), normal, pressed, Color.BLACK));
        return view;
    }
}
