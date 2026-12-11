package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

/** OriGram's centered, full-accent toggle used in settings panels. */
public class OriGramToggleButton extends TextView implements Theme.Colorable {
    private final Theme.ResourcesProvider provider;
    private boolean checked;

    public OriGramToggleButton(Context context, Theme.ResourcesProvider provider, CharSequence title) {
        super(context);
        this.provider = provider;
        setText(title);
        setTextSize(15);
        setTypeface(AndroidUtilities.bold());
        setGravity(Gravity.CENTER);
        setMaxLines(3);
        setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(8));
        setMinHeight(AndroidUtilities.dp(44));
        setClickable(true);
        setFocusable(true);
        updateColors();
    }

    public void setChecked(boolean value) {
        if (checked == value) return;
        checked = value;
        updateColors();
    }

    public boolean isChecked() { return checked; }

    @Override public void updateColors() {
        int normal = Theme.getColor(checked ? Theme.key_featuredStickers_addButton
                : Theme.key_windowBackgroundWhite, provider);
        if (!checked && normal == Theme.getColor(Theme.key_dialogBackground, provider)) {
            normal = Theme.getColor(Theme.key_windowBackgroundGray, provider);
        }
        int pressed = Theme.getColor(checked ? Theme.key_featuredStickers_addButtonPressed
                : Theme.key_listSelector, provider);
        setTextColor(Theme.getColor(checked ? Theme.key_featuredStickers_buttonText
                : Theme.key_windowBackgroundWhiteBlackText, provider));
        setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(16), normal, pressed, 0xFF000000));
        setSelected(checked);
    }

    @Override public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_featuredStickers_addButton);
        keys.add(Theme.key_featuredStickers_addButtonPressed);
        keys.add(Theme.key_featuredStickers_buttonText);
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_windowBackgroundGray);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_listSelector);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }
}
