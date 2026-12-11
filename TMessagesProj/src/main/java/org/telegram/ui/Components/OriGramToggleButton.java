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
    private android.graphics.drawable.Drawable leadingIcon, checkedIcon, uncheckedIcon;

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

    /** Weather buttons use symmetric side slots, so the label itself stays centered. */
    public void setWeatherIcons(int resId) {
        leadingIcon = getContext().getDrawable(resId).mutate();
        checkedIcon = getContext().getDrawable(org.telegram.messenger.R.drawable.origram_weather_lucide_check).mutate();
        uncheckedIcon = getContext().getDrawable(org.telegram.messenger.R.drawable.origram_weather_lucide_x).mutate();
        int horizontal = AndroidUtilities.dp(30);
        setPadding(horizontal, getPaddingTop(), horizontal, getPaddingBottom());
        invalidate();
    }

    private void drawWeatherIcon(android.graphics.Canvas canvas, android.graphics.drawable.Drawable drawable,
                                 int centerX, int size, int color, int alpha) {
        if (drawable == null) return;
        int left = centerX - size / 2, top = (getHeight() - size) / 2;
        drawable.setBounds(left, top, left + size, top + size);
        drawable.setTint(color);
        drawable.setAlpha(alpha);
        drawable.draw(canvas);
    }

    @Override protected void onDraw(android.graphics.Canvas canvas) {
        super.onDraw(canvas);
        if (leadingIcon == null) return;
        int inset = AndroidUtilities.dp(16);
        int color = getCurrentTextColor();
        drawWeatherIcon(canvas, leadingIcon, inset, AndroidUtilities.dp(18), color, 255);
        drawWeatherIcon(canvas, checked ? checkedIcon : uncheckedIcon, getWidth() - inset,
                AndroidUtilities.dp(16), color, checked ? 255 : 135);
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
        invalidate();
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
