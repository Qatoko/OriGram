package org.telegram.ui.Components;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

public final class OriGramTransitionPanel {
    private OriGramTransitionPanel() {}

    public static String[] styleLabels() {
        return new String[]{ogText("predictive_back_horizontal"), ogText("predictive_back_classic"),
                ogText("predictive_back_depth"), ogText("predictive_back_vertical"),
                ogText("predictive_back_book"), ogText("predictive_back_liquid"),
                ogText("predictive_back_cube"), ogText("predictive_back_space")};
    }

    public static int[] styleIcons() {
        return new int[]{R.drawable.ori_transition_horizontal, R.drawable.ori_transition_parallax,
                R.drawable.ori_transition_depth, R.drawable.ori_transition_vertical,
                R.drawable.ori_transition_book, R.drawable.ori_transition_circle,
                R.drawable.ori_transition_cube, R.drawable.ori_transition_space};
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
        OriGramSettingsCapsules.addControlSheetTitle(content, provider, ogText("predictive_back_style"));
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        final int[] styles = SharedConfig.oriGramTransitionStyles();
        final String[] labels = styleLabels();
        final int[] icons = styleIcons();
        final String[] titles = {"predictive_back_enter", "predictive_back_exit", "predictive_back_system"};
        final OriGramDropdown[] rows = new OriGramDropdown[titles.length];
        for (int i = 0; i < titles.length; i++) {
            final int scope = i;
            rows[i] = new OriGramDropdown(context, provider, ogText(titles[i]), labels,
                    index -> SharedConfig.getOriGramCustomTransition(scope) == styles[index],
                    index -> SharedConfig.setOriGramCustomTransition(scope, styles[index]), false, sheet);
            rows[i].setChoiceIcons(icons);
            content.addView(rows[i], new LinearLayout.LayoutParams(-1, -2));
        }
        OriGramSettingsCapsules.wrap(content, provider, null, rows);
        OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false);
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setOriGramWindowHost(owner, null);
        sheet.setCanDismissWithSwipe(false);
        sheet.setAllowNestedScroll(false);
        owner.showDialog(sheet);
    }
}
