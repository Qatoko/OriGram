package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import java.util.HashSet;

/** Centered settings action. The shape identifies what happens, not a row of unrelated icons. */
public class OriGramActionButton extends OriGramPressMotion.Text implements Theme.Colorable {
    @Override protected boolean pressWholeSurface() { return true; }

    public enum Kind { ACTION, PANEL, PAGE, COLLECTION, DESTRUCTIVE, EXPAND, PAGE_ICON }
    private final Theme.ResourcesProvider provider;
    private final Kind kind;
    private boolean exceptionStyle;
    private boolean accentLabel;
    private boolean compact;
    private boolean expanded;
    private float expansionProgress;
    private android.animation.ValueAnimator expansionAnimator;
    private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    public OriGramActionButton(Context context, Theme.ResourcesProvider provider, Kind kind, CharSequence label) {
        super(context);
        this.provider = provider;
        this.kind = kind;
        setGravity(Gravity.CENTER);
        setTextSize(OriGramSettingsCapsules.CONTROL_TITLE_SP);
        setMinHeight(dp(OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP));
        setClickable(true);
        setFocusable(true);
        setText(label);
        updateColors();
    }

    public void setExpanded(boolean value) {
        if (expanded == value) return;
        expanded = value;
        cancelExpansion();
        if (kind != Kind.EXPAND || !isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            settleExpansion();
            return;
        }
        final android.animation.ValueAnimator animator =
                android.animation.ValueAnimator.ofFloat(expansionProgress, value ? 1f : 0f);
        expansionAnimator = animator;
        animator.setDuration(OriGramSheetMotion.HEIGHT_DURATION);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(a -> {
            if (expansionAnimator != a) return;
            expansionProgress = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (expansionAnimator == animation) settleExpansion();
            }
        });
        animator.start();
    }

    private void cancelExpansion() {
        android.animation.ValueAnimator old = expansionAnimator;
        expansionAnimator = null;
        if (old != null) old.cancel();
    }

    private void settleExpansion() {
        cancelExpansion();
        expansionProgress = expanded ? 1f : 0f;
        invalidate();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled && expansionAnimator != null) settleExpansion();
    }

    @Override protected void onVisibilityChanged(android.view.View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && expansionAnimator != null) settleExpansion();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && expansionAnimator != null) settleExpansion();
    }

    @Override protected void onDetachedFromWindow() {
        settleExpansion();
        super.onDetachedFromWindow();
    }

    private int color(int key) { return Theme.getColor(key, provider); }

    /** A local override is independent of the action's navigation/shape. */
    public void setExceptionStyle(boolean enabled) {
        if (exceptionStyle == enabled) return;
        exceptionStyle = enabled;
        updateColors();
    }

    /** Compact action inside a pack header; keep the shared surface and press motion. */
    public void setCompact(boolean value) {
        if (compact == value) return;
        compact = value;
        setMinHeight(dp(value ? 32 : OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP));
        setTextSize(value ? 14 : OriGramSettingsCapsules.CONTROL_TITLE_SP);
        updateColors();
    }

    /** Highlight a primary action without tinting its shared capsule. */
    public void setAccentLabel(boolean enabled) {
        if (accentLabel == enabled) return;
        accentLabel = enabled;
        updateColors();
    }

    private static float hueDistance(float a, float b) {
        float d = Math.abs(a - b) % 360f;
        return Math.min(d, 360f - d);
    }

    private int exceptionAccent(int base) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color(Theme.key_featuredStickers_addButton), hsl);
        float hue = hsl[1] < .08f ? 200f : (hsl[0] + 180f) % 360f;
        float[] danger = new float[3];
        ColorUtils.colorToHSL(color(Theme.key_text_RedBold), danger);
        // Keep semantic exceptions distinct from destructive reds.
        if (hueDistance(hue, 0f) < 35f || hueDistance(hue, danger[0]) < 35f) {
            hue = hue < 90f ? 55f : 305f;
            if (hueDistance(hue, danger[0]) < 35f) hue = hue == 55f ? 305f : 55f;
        }
        hsl[0] = hue;
        hsl[1] = Math.max(.40f, Math.min(.68f, hsl[1]));
        int surface = ColorUtils.setAlphaComponent(base, 255);
        float target = Math.max(.26f, Math.min(.78f, hsl[2]));
        int best = ColorUtils.HSLToColor(hsl);
        double bestContrast = 0;
        float bestDistance = Float.MAX_VALUE;
        boolean found = false;
        // Test the shared neutral background, preserving hue in light and AMOLED themes.
        for (int step = 0; step <= 100; step++) {
            hsl[2] = step / 100f;
            int candidate = ColorUtils.HSLToColor(hsl);
            double contrast = ColorUtils.calculateContrast(candidate, surface);
            float distance = Math.abs(hsl[2] - target);
            if (contrast >= 4.5) {
                if (!found || distance < bestDistance) {
                    best = candidate; bestDistance = distance; found = true;
                }
            } else if (!found && contrast > bestContrast) {
                best = candidate; bestContrast = contrast;
            }
        }
        return best;
    }

    /** Extra symmetric space for a settings action with custom side artwork. */
    protected int sidePaddingDp() {
        return kind == Kind.PAGE_ICON ? 0 : kind == Kind.PAGE || kind == Kind.EXPAND
                ? OriGramSettingsCapsules.MARKED_CONTROL_SIDE_PADDING_DP
                : OriGramSettingsCapsules.CONTROL_SIDE_PADDING_DP;
    }

    @Override public void updateColors() {
        int base = OriGramSettingsCapsules.controlSurfaceColor(provider);
        if (exceptionStyle && kind != Kind.DESTRUCTIVE) {
            int accent = exceptionAccent(base);
            setTextColor(accent);
        } else {
            setTextColor(kind == Kind.DESTRUCTIVE ? color(Theme.key_text_RedBold)
                    : OriGramSettingsCapsules.selectionLabelColor(provider, accentLabel));
        }
        Drawable front = Theme.createSimpleSelectorRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), base, color(Theme.key_listSelector), 0xFF000000);
        if (kind == Kind.COLLECTION) {
            Drawable far = Theme.createRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), OriGramSettingsCapsules.controlSurfaceColor(provider));
            Drawable near = Theme.createRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), OriGramSettingsCapsules.sectionSurfaceColor(provider));
            LayerDrawable layers = new LayerDrawable(new Drawable[]{far, near, front});
            layers.setLayerInset(0, dp(12), 0, dp(12), dp(10));
            layers.setLayerInset(1, dp(6), dp(5), dp(6), dp(5));
            layers.setLayerInset(2, 0, dp(10), 0, 0);
            setBackground(layers);
        } else {
            setBackground(front);
        }
        int side = dp(sidePaddingDp());
        int vertical = OriGramSettingsCapsules.CONTROL_VERTICAL_PADDING_DP;
        setPadding(side, compact ? 0 : dp(kind == Kind.PANEL ? 15 : kind == Kind.COLLECTION ? 18 : vertical), side, compact ? 0 : dp(vertical));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        marker.setColor(OriGramSettingsCapsules.secondaryTextColor(provider));
        if (kind == Kind.PANEL) {
            marker.setStyle(Paint.Style.FILL);
            float x = getWidth() / 2f;
            float y = length() == 0 ? getHeight() / 2f : dp(7);
            canvas.drawRoundRect(x - dp(10), y - dp(1.5f), x + dp(10), y + dp(1.5f), dp(2), dp(2), marker);
        } else if (kind == Kind.EXPAND) {
            float y = getHeight() / 2f;
            OriGramDropdown.drawChevron(canvas, marker, arrow, dp(22), y, expansionProgress);
            OriGramDropdown.drawChevron(canvas, marker, arrow, getWidth() - dp(22), y, expansionProgress);
        } else if (kind == Kind.PAGE || kind == Kind.PAGE_ICON) {
            marker.setStyle(Paint.Style.STROKE);
            marker.setStrokeWidth(dp(1.7f));
            marker.setStrokeCap(Paint.Cap.ROUND);
            marker.setStrokeJoin(Paint.Join.ROUND);
            float x = kind == Kind.PAGE_ICON ? getWidth() / 2f : getWidth() - dp(17), y = getHeight() / 2f;
            arrow.rewind();
            arrow.moveTo(x - dp(2), y - dp(4));
            arrow.lineTo(x + dp(2), y);
            arrow.lineTo(x - dp(2), y + dp(4));
            canvas.drawPath(arrow, marker);
        }
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }

    @Override public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_windowBackgroundGray);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText);
        keys.add(Theme.key_text_RedBold);
        keys.add(Theme.key_featuredStickers_addButton);
        keys.add(Theme.key_listSelector);
    }
}
