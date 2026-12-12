package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

/** Local and global timestamp settings, shared by every live-preview editor. */
public final class OriGramSecondsControl extends LinearLayout {
    private final Theme.ResourcesProvider provider;
    private final int area;
    private final Runnable changed;
    private final TextView label;
    private final LinearLayout capsule;
    private final OriGramToggleButton local, everywhere;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    public OriGramSecondsControl(Context context, Theme.ResourcesProvider provider, int area, Runnable changed) {
        super(context);
        this.provider = provider;
        this.area = area;
        this.changed = changed;
        setOrientation(VERTICAL);
        label = new TextView(context);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(15);
        label.setText(LocaleController.getString(R.string.OriGramShowSeconds));
        addView(label, new LayoutParams(-1, dp(28)));

        capsule = new LinearLayout(context);
        capsule.setOrientation(HORIZONTAL);
        capsule.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        capsule.setPadding(dp(3), dp(3), dp(3), dp(3));
        local = new OriGramToggleButton(context, provider, "");
        everywhere = new OriGramToggleButton(context, provider, "");
        local.setSingleLine(true);
        everywhere.setSingleLine(true);
        local.setOnClickListener(v -> {
            SharedConfig.setOriGramSeconds(area, !SharedConfig.getOriGramSeconds(area));
            afterChange();
        });
        everywhere.setOnClickListener(v -> {
            SharedConfig.setAllOriGramSeconds(SharedConfig.getOriGramSecondsState() != 2);
            afterChange();
        });
        capsule.addView(local, new LayoutParams(0, -2, 1));
        LayoutParams right = new LayoutParams(0, -2, 1);
        right.leftMargin = dp(3);
        capsule.addView(everywhere, right);
        addView(capsule, new LayoutParams(-1, -2));
        updateColors();
        refresh();
    }

    private void afterChange() {
        refresh();
        if (changed != null) changed.run();
    }

    public void refresh() {
        boolean enabled = SharedConfig.getOriGramSeconds(area);
        int state = SharedConfig.getOriGramSecondsState();
        String here = russian ? "Здесь" : "Here";
        String all = russian ? "Везде" : "Everywhere";
        local.setText(here + (enabled ? "  ✓" : "  ×"));
        local.setChecked(enabled);
        everywhere.setText(all + (state == 2 ? "  ✓" : state == 1 ? "  −" : "  ×"));
        everywhere.setChecked(state == 2);
        local.setContentDescription(here + ", " + (enabled ? (russian ? "включено" : "on") : (russian ? "выключено" : "off")));
        everywhere.setContentDescription(all + ", " + (state == 2 ? (russian ? "включено" : "on") : state == 1 ? (russian ? "частично" : "partially on") : (russian ? "выключено" : "off")));
    }

    public void updateColors() {
        label.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        capsule.setBackground(OriGramPreviewEditor.tabSurface(Theme.getColor(Theme.key_windowBackgroundGray, provider)));
        local.updateColors();
        everywhere.updateColors();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }
}
