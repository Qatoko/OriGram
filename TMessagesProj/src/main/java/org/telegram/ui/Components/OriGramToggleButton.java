package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

/** OriGram's centered toggle with muted theme-accent fill by default. */
public class OriGramToggleButton extends OriGramPressMotion.Text implements Theme.Colorable {
    @Override protected boolean pressWholeSurface() { return true; }

    private final Theme.ResourcesProvider provider;
    private boolean checked;
    private boolean mutedAccent = true;
    private boolean dependentStyle;
    private boolean morphLabelHidden;
    private android.animation.ValueAnimator colorAnimator;
    private android.graphics.drawable.GradientDrawable animatedSurface;

    public OriGramToggleButton(Context context, Theme.ResourcesProvider provider, CharSequence title) {
        super(context);
        this.provider = provider;
        setText(title);
        setTextSize(OriGramSettingsCapsules.CONTROL_TITLE_SP);
        setTypeface(AndroidUtilities.bold());
        setGravity(Gravity.CENTER);
        setMaxLines(3);
        int side = AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_SIDE_PADDING_DP);
        int vertical = AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_VERTICAL_PADDING_DP);
        setPadding(side, vertical, side, vertical);
        setMinHeight(AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP));
        setClickable(true);
        setFocusable(true);
        updateColors();
    }

    /** The icon and title form one centered label, without state glyphs. */
    public void setLabelIcon(int resId) {
        OriGramInlineLabelIcon.apply(this, resId);
    }

    /** Compatibility for existing weather control bindings. */
    public void setWeatherIcons(int resId) {
        setLabelIcon(resId);
    }

    public void setChecked(boolean value) {
        if (checked == value) return;
        int oldText = getCurrentTextColor();
        int oldSurface = animatedSurface != null ? animatedSurface.getColor().getDefaultColor() : surface(checked);

        cancelColorAnimation();
        checked = value;
        if (!isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            updateColors();
            return;
        }
        final int targetSurface = surface(checked);
        final int targetText = textColor(checked);

        animatedSurface = new android.graphics.drawable.GradientDrawable();
        animatedSurface.setCornerRadius(AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP));
        animatedSurface.setColor(oldSurface);
        setBackground(animatedSurface);
        setSelected(checked);
        colorAnimator = android.animation.ValueAnimator.ofFloat(0f,1f);
        colorAnimator.setDuration(220L);
        colorAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        colorAnimator.addUpdateListener(anim -> {
            if (colorAnimator != anim || animatedSurface == null) return;
            float t = (Float) anim.getAnimatedValue();
            animatedSurface.setColor(androidx.core.graphics.ColorUtils.blendARGB(oldSurface,targetSurface,t));
            setTextColor(androidx.core.graphics.ColorUtils.blendARGB(oldText,targetText,t));

            invalidate();
        });
        colorAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (colorAnimator != animation) return;
                colorAnimator = null; animatedSurface = null;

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

    @Override protected void onVisibilityChanged(android.view.View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && colorAnimator != null) updateColors();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && colorAnimator != null) updateColors();
    }

    @Override protected void onDetachedFromWindow() {
        updateColors();
        super.onDetachedFromWindow();
    }

    @Override public void setEnabled(boolean enabled) {
        boolean changed = enabled != isEnabled();
        super.setEnabled(enabled);
        if (changed) {
            setAlpha(enabled ? 1f : .45f);
            if (!enabled && colorAnimator != null) updateColors();
        }
    }

    // The preview morph draws the label independently of the button background.
    void setMorphLabelHidden(boolean hidden) { morphLabelHidden = hidden; }

    void drawMorphLabel(android.graphics.Canvas canvas) { super.onDraw(canvas); }

    @Override protected void onDraw(android.graphics.Canvas canvas) {
        if (!morphLabelHidden) super.onDraw(canvas);
    }

    public boolean isChecked() { return checked; }

    /** Settings may use the same accent fill as a fully filled capsule slider. */
    public void setMutedAccent(boolean muted) {
        if (mutedAccent == muted) return;
        mutedAccent = muted;
        cancelColorAnimation();

        updateColors();
    }

    /** A subordinate setting keeps its own state but is visually quieter. */
    public void setDependentStyle(boolean dependent) {
        if (dependentStyle == dependent) return;
        dependentStyle = dependent;
        setTextSize(dependent ? 14 : OriGramSettingsCapsules.CONTROL_TITLE_SP);
        setMinHeight(AndroidUtilities.dp(dependent ? 38 : OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP));
        int vertical = AndroidUtilities.dp(dependent ? 6 : OriGramSettingsCapsules.CONTROL_VERTICAL_PADDING_DP);
        int side = AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_SIDE_PADDING_DP);
        setPadding(side, vertical, side, vertical);
        updateColors();
    }

    private int textColor(boolean state) {
        return Theme.getColor(state && !mutedAccent && !dependentStyle ? Theme.key_featuredStickers_buttonText
                : Theme.key_windowBackgroundWhiteBlackText, provider);
    }

    private int surface(boolean state) {
        int base = OriGramSettingsCapsules.controlSurfaceColor(provider);
        if (!state) return base;
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, provider);
        if (dependentStyle) return androidx.core.graphics.ColorUtils.blendARGB(base, accent, OriGramSliderStyle.FILL_ACCENT_FRACTION * .5f);
        return mutedAccent ? OriGramSliderStyle.fillColor(base, accent) : accent;
    }

    @Override public void updateColors() {
        cancelColorAnimation();

        int normal = surface(checked);
        int pressed = checked && (mutedAccent || dependentStyle)
                ? androidx.core.graphics.ColorUtils.blendARGB(normal, surface(false), .14f)
                : Theme.getColor(checked ? Theme.key_featuredStickers_addButtonPressed
                        : Theme.key_listSelector, provider);
        setTextColor(textColor(checked));
        setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), normal, pressed, 0xFF000000));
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
