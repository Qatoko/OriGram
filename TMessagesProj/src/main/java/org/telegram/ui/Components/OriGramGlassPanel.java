package org.telegram.ui.Components;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;

/** One global mode for native interface glass, independent of battery presets. */
public final class OriGramGlassPanel {
    private OriGramGlassPanel() {}

    private static String label(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    public static String title() { return label("Стекло", "Glass"); }

    public static String modeLabel(int mode) {
        switch (mode) {
            case LiteMode.ORIGRAM_GLASS_OFF: return label("Без стекла", "No glass");
            case LiteMode.ORIGRAM_GLASS_LIQUID: return label("Жидкое стекло", "Liquid glass");
            default: return label("Нативное стекло", "Native glass");
        }
    }

    public static void show(BaseFragment owner, Runnable changed) {
        Context context = owner.getParentActivity();
        if (context == null) return;
        Theme.ResourcesProvider provider = owner.getResourceProvider();
        BottomSheet sheet = new BottomSheet.Builder(context, false, provider).create();
        OriGramSheetMotion.AnimatedNestedScrollView scroll = new OriGramSheetMotion.AnimatedNestedScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setNestedScrollingEnabled(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));

        final String[] hints = {
                label("Непрозрачные капсулы", "Opaque capsules"),
                label("Размытие интерфейса Telegram", "Telegram interface blur"),
                label("Пока используется нативное стекло", "Uses native glass for now")
        };
        final OriGramToggleButton[] rows = new OriGramToggleButton[3];
        for (int i = 0; i < rows.length; i++) {
            final int mode = i;
            rows[i] = new OriGramToggleButton(context, provider,
                    OriGramSettingsCapsules.labelWithHint(modeLabel(mode), hints[i], provider));
            rows[i].setMaxLines(4);
            rows[i].setChecked(LiteMode.getOriGramGlassMode() == mode);
            rows[i].setOnClickListener(v -> {
                LiteMode.setOriGramGlassMode(mode);
                for (int j = 0; j < rows.length; j++) rows[j].setChecked(j == mode);
                if (changed != null) changed.run();
            });
            content.addView(rows[i], new LinearLayout.LayoutParams(-1, -2));
        }
        OriGramSettingsCapsules.wrap(content, provider, null, rows);
        OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        OriGramSettingsCapsules.FloatingSheetHeader header =
                new OriGramSettingsCapsules.FloatingSheetHeader(scroll, provider, title());
        header.install(sheet);
        sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false);
        sheet.setOriGramWindowHost(owner, null);
        sheet.setCanDismissWithSwipe(false);
        sheet.setAllowNestedScroll(false);
        owner.showDialog(sheet);
    }
}
