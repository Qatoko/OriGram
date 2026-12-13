package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

/** OriGram's centered, full-accent toggle used in settings panels. */
public class OriGramToggleButton extends OriGramPressMotion.Text implements Theme.Colorable {
    private final Theme.ResourcesProvider provider;
    private boolean checked;
    private boolean mutedAccent;
    private android.animation.ValueAnimator colorAnimator;
    private android.graphics.drawable.GradientDrawable animatedSurface;
    private float indicatorProgress;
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
        indicatorProgress = checked ? 1f : 0f;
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
        int iconSize = AndroidUtilities.dp(16);
        drawWeatherIcon(canvas, uncheckedIcon, getWidth() - inset,
                Math.round(iconSize * (1f - .28f * indicatorProgress)),
                color, Math.round(135f * (1f - indicatorProgress)));
        drawWeatherIcon(canvas, checkedIcon, getWidth() - inset,
                Math.round(iconSize * (.72f + .28f * indicatorProgress)),
                color, Math.round(255f * indicatorProgress));
    }

    public void setChecked(boolean value) {
        if (checked == value) return;
        int oldText = getCurrentTextColor();
        int oldSurface = animatedSurface != null ? animatedSurface.getColor().getDefaultColor() : surface(checked);
        float oldIndicator = indicatorProgress;
        cancelColorAnimation();
        checked = value;
        if (!isAttachedToWindow() || !isShown()) {
            indicatorProgress = checked ? 1f : 0f;
            updateColors();
            return;
        }
        final int targetSurface = surface(checked);
        final int targetText = textColor(checked);
        final float targetIndicator = checked ? 1f : 0f;
        animatedSurface = new android.graphics.drawable.GradientDrawable();
        animatedSurface.setCornerRadius(AndroidUtilities.dp(16));
        animatedSurface.setColor(oldSurface);
        setBackground(animatedSurface);
        setSelected(checked);
        colorAnimator = android.animation.ValueAnimator.ofFloat(0f,1f);
        colorAnimator.setDuration(220L);
        colorAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        colorAnimator.addUpdateListener(anim -> {
            float t = (Float) anim.getAnimatedValue();
            animatedSurface.setColor(androidx.core.graphics.ColorUtils.blendARGB(oldSurface,targetSurface,t));
            setTextColor(androidx.core.graphics.ColorUtils.blendARGB(oldText,targetText,t));
            indicatorProgress = oldIndicator + (targetIndicator-oldIndicator)*t;
            invalidate();
        });
        colorAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (colorAnimator != animation) return;
                colorAnimator = null; animatedSurface = null;
                indicatorProgress = checked ? 1f : 0f;
                updateColors();
            }
        });
        colorAnimator.start();
    }

    private void cancelColorAnimation() {
        android.animation.ValueAnimator previous = colorAnimator;
        colorAnimator = null;
        if (previous != null) previous.cancel();
        animatedSurface = null;
    }

    @Override protected void onDetachedFromWindow() {
        cancelColorAnimation();
        indicatorProgress = checked ? 1f : 0f;
        updateColors();
        super.onDetachedFromWindow();
    }

    public boolean isChecked() { return checked; }

    /** Settings may use the same accent fill as a fully filled capsule slider. */
    public void setMutedAccent(boolean muted) {
        if (mutedAccent == muted) return;
        mutedAccent = muted;
        cancelColorAnimation();
        indicatorProgress = checked ? 1f : 0f;
        updateColors();
    }

    private int textColor(boolean state) {
        return Theme.getColor(state && !mutedAccent ? Theme.key_featuredStickers_buttonText
                : Theme.key_windowBackgroundWhiteBlackText, provider);
    }

    private int surface(boolean state) {
        int base = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
        if (base == Theme.getColor(Theme.key_dialogBackground, provider)) {
            base = Theme.getColor(Theme.key_windowBackgroundGray, provider);
        }
        if (!state) return base;
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, provider);
        return mutedAccent ? OriGramSliderStyle.fillColor(base, accent) : accent;
    }

    @Override public void updateColors() {
        cancelColorAnimation();
        indicatorProgress = checked ? 1f : 0f;
        int normal = surface(checked);
        int pressed = checked && mutedAccent
                ? androidx.core.graphics.ColorUtils.blendARGB(normal, surface(false), .14f)
                : Theme.getColor(checked ? Theme.key_featuredStickers_addButtonPressed
                        : Theme.key_listSelector, provider);
        setTextColor(textColor(checked));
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
