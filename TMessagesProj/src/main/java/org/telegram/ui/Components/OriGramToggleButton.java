package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

/** OriGram's centered toggle with a stable surface and theme-accent label. */
public class OriGramToggleButton extends OriGramPressMotion.Text implements Theme.Colorable {
    @Override protected boolean pressWholeSurface() { return true; }

    private final Theme.ResourcesProvider provider;
    private boolean checked;
    private boolean dependentStyle, flatMenuStyle;
    private boolean morphLabelHidden;
    private android.animation.ValueAnimator colorAnimator;
    private int animatedTargetText;
    private int surfaceColor, selectorColor;
    private boolean surfaceInitialized;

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

        cancelColorAnimation();
        checked = value;
        if (!isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            updateColors();
            return;
        }
        final int targetText = textColor(checked);
        animatedTargetText = targetText;

        setSelected(checked);
        colorAnimator = OriGramPreviewTransition.stateAnimator(0f, 1f);
        colorAnimator.addUpdateListener(anim -> {
            if (colorAnimator != anim) return;
            float t = (Float) anim.getAnimatedValue();
            setTextColor(androidx.core.graphics.ColorUtils.blendARGB(oldText,targetText,t));

            invalidate();
        });
        colorAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (colorAnimator != animation) return;
                colorAnimator = null;
                setTextColor(targetText);
                invalidate();
            }
        });
        colorAnimator.start();
    }

    private void cancelColorAnimation() {
        android.animation.ValueAnimator previous = colorAnimator;
        colorAnimator = null;
        if (previous != null) previous.cancel();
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
        cancelColorAnimation();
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

    /** Compatibility with older callers; all settings now share the label-only accent. */
    @Deprecated public void setMutedAccent(boolean muted) {}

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

    /** Dropdown rows share the popup surface instead of nested dark capsules. */
    public void setFlatMenuStyle(boolean flat) {
        if (flatMenuStyle == flat) return;
        flatMenuStyle = flat;
        updateColors();
    }

    private int textColor(boolean state) {
        return OriGramSettingsCapsules.selectionLabelColor(provider, state);
    }

    @Override public void updateColors() {
        int normal = flatMenuStyle ? 0 : OriGramSettingsCapsules.controlSurfaceColor(provider);
        int pressed = Theme.getColor(Theme.key_listSelector, provider);
        int target = textColor(checked);
        // Retain the stateful selector during ordinary rebinding and color morphs.
        // Replacing it during a second press restarts or cuts off its feedback.
        if (!surfaceInitialized || getBackground() == null || surfaceColor != normal || selectorColor != pressed) {
            surfaceInitialized = true;
            surfaceColor = normal;
            selectorColor = pressed;
            setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), normal, pressed, 0xFF000000));
        }
        if (colorAnimator == null || animatedTargetText != target || !isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            cancelColorAnimation();
            setTextColor(target);
        }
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
