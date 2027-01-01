package org.telegram.ui.Components;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramTransitionWeights;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

/** The shared native sheet edits two independent weighted pools, not the navigation stack. */
public final class OriGramTransitionPanel {
    private OriGramTransitionPanel() {}

    public static String[] styleLabels() {
        return new String[]{"Telegram", ogText("predictive_back_classic"),
                ogText("predictive_back_depth"), ogText("predictive_back_vertical"),
                ogText("predictive_back_book"), ogText("predictive_back_liquid")};
    }

    public static void show(BaseFragment owner) {
        Context context = owner.getParentActivity();
        if (context == null) return;
        Theme.ResourcesProvider provider = owner.getResourceProvider();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, provider);
        OriGramSheetMotion.AnimatedNestedScrollView scroll = new OriGramSheetMotion.AnimatedNestedScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setNestedScrollingEnabled(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.addControlSheetTitle(content, provider, ogText("predictive_back_custom"));
        new Editor(context, provider, content);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false);
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setOriGramWindowHost(owner, null);
        sheet.setCanDismissWithSwipe(false);
        sheet.setAllowNestedScroll(false);
        owner.showDialog(sheet);
    }

    private static final class Editor {
        private final int[] styles = SharedConfig.oriGramTransitionStyles();
        private final OriGramCapsuleSlider[] sliders = new OriGramCapsuleSlider[styles.length];
        private final OriGramToggleButton forwardTab, backTab;
        private final TextView hint;
        private boolean forward = true;
        private int[] weights = SharedConfig.oriGramTransitionWeights(true);

        Editor(Context context, Theme.ResourcesProvider provider, LinearLayout content) {
            LinearLayout tabs = new LinearLayout(context);
            tabs.setOrientation(LinearLayout.HORIZONTAL);
            tabs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            forwardTab = new OriGramToggleButton(context, provider, ogText("predictive_back_forward"));
            backTab = new OriGramToggleButton(context, provider, ogText("predictive_back_backward"));
            tabs.addView(forwardTab, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1f);
            right.leftMargin = dp(OriGramSettingsCapsules.ROW_SIDE_DP);
            tabs.addView(backTab, right);
            content.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
            forwardTab.setOnClickListener(v -> selectDirection(true));
            backTab.setOnClickListener(v -> selectDirection(false));
            hint = OriGramSettingsCapsules.heading(context, provider, ogText("predictive_back_weights_hint"));
            hint.setGravity(android.view.Gravity.CENTER);
            hint.setPadding(dp(8), dp(8), dp(8), dp(8));
            content.addView(hint, new LinearLayout.LayoutParams(-1, -2));
            String[] labels = styleLabels();
            for (int i = 0; i < sliders.length; i++) {
                final int index = i;
                OriGramCapsuleSlider slider = sliders[i] = new OriGramCapsuleSlider(context, provider, labels[i],
                        value -> format(index, value), value -> {
                    SharedConfig.setOriGramTransitionWeight(forward, styles[index], value);
                    weights = SharedConfig.oriGramTransitionWeights(forward);
                    refresh();
                }, false, true);
                content.addView(slider, new LinearLayout.LayoutParams(-1, -2));
            }
            OriGramSettingsCapsules.wrap(content, provider, null, sliders);
            refresh();
        }

        private String format(int index, int weight) {
            float percent = OriGramTransitionWeights.probability(weights, index, weight);
            return java.text.NumberFormat.getIntegerInstance().format(weight) + " · "
                    + java.text.NumberFormat.getPercentInstance().format(percent / 100f);
        }

        private void selectDirection(boolean next) {
            if (forward == next) return;
            // Do not redirect a still-active slider gesture into the other direction.
            for (OriGramCapsuleSlider slider : sliders) if (slider.isDragging()) return;
            forward = next;
            weights = SharedConfig.oriGramTransitionWeights(forward);
            refresh();
        }

        private void refresh() {
            forwardTab.setChecked(forward);
            backTab.setChecked(!forward);
            hint.setText(ogText(OriGramTransitionWeights.total(weights) == 0
                    ? "predictive_back_weight_fallback" : "predictive_back_weights_hint"));
            for (int i = 0; i < sliders.length; i++) sliders[i].setState(0, 100, weights[i]);
        }
    }
}
