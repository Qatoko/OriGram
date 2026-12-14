package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.function.BooleanSupplier;

/** One transition clock for the inline editors, with the same motion policy
 * available to the weather preview hosted by BottomSheet. */
public final class OriGramPreviewTransition {
    private OriGramPreviewTransition() {}

    public static final int OPEN_DURATION = 300;
    public static final int CLOSE_DURATION = 240;

    public static float lerp(float from, float to, float progress) {
        return from + (to - from) * progress;
    }

    private static float clamp(float progress) {
        return Math.max(0f, Math.min(1f, progress));
    }

    public static ValueAnimator progressAnimator(float from, float to, long duration) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(duration);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        return animator;
    }

    public static float returnAlpha(float progress) {
        return 1f - clamp((progress - .55f) / .45f);
    }

    public static float translationToRow(View host, View preview, int rowY) {
        if (rowY < 0) return preview.getTranslationY();
        int[] source = new int[2], root = new int[2];
        preview.getLocationOnScreen(source);
        host.getLocationOnScreen(root);
        return preview.getTranslationY() + rowY - source[1] + root[1];
    }

    public static void open(View host, View panel, View preview, Drawable surface,
                            int sourceY, OriGramPreviewBackground background,
                            BooleanSupplier valid, Runnable finish) {
        open(host, panel, preview, surface, sourceY, null, background, valid, finish);
    }

    public static void open(View host, View panel, View preview, Drawable surface,
                            int sourceY, RectF anchor, OriGramPreviewBackground background,
                            BooleanSupplier valid, Runnable finish) {
        if (panel instanceof OriGramPreviewEditor.Panel) ((OriGramPreviewEditor.Panel) panel).setOpeningTransition(true);
        panel.setAlpha(0f);
        preview.setAlpha(0f);
        host.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                                                 int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (host.getHeight() == 0) return;
                host.removeOnLayoutChangeListener(this);
                if (!valid.getAsBoolean()) return;
                final float panelStart = panel.getHeight();
                final float previewStart = translationToRow(host, preview, sourceY);
                panel.setTranslationY(panelStart);
                preview.setTranslationY(previewStart);
                final boolean anchored = anchor != null && !anchor.isEmpty() && preview.getParent() instanceof View;
                final int[] origin = new int[2];
                if (anchored) applyAnchor(preview, (View) preview.getParent(), anchor, 0f, 0f, origin);
                // Touch cannot compete with the opening animator. System Back
                // can still take it over via beginBack, even mid-transition.
                background.animateProgress(OPEN_DURATION, p -> {
                    if (!valid.getAsBoolean()) return;
                    panel.setTranslationY(lerp(panelStart, 0f, p));
                    panel.setAlpha(p);
                    if (anchored) applyAnchor(preview, (View) preview.getParent(), anchor, p, 0f, origin);
                    else {
                        preview.setTranslationY(lerp(previewStart, 0f, p));
                        preview.setAlpha(p);
                    }
                    surface.setAlpha(Math.round(255f * p));
                }, () -> {
                    if (panel instanceof OriGramPreviewEditor.Panel) ((OriGramPreviewEditor.Panel) panel).setOpeningTransition(false);
                    if (valid.getAsBoolean()) finish.run();
                });
            }
        });
    }

    public static void close(View host, View panel, View preview, Drawable surface,
                             int targetY, OriGramPreviewBackground background, Runnable finish) {
        close(host, panel, preview, surface, targetY, null, background, finish);
    }

    public static void close(View host, View panel, View preview, Drawable surface,
                             int targetY, RectF anchor, OriGramPreviewBackground background, Runnable finish) {
        panel.animate().cancel();
        preview.animate().cancel();
        final float panelStart = panel.getTranslationY(), panelEnd = panel.getHeight();
        final float panelAlpha = panel.getAlpha(), previewAlpha = preview.getAlpha();
        final float previewStart = preview.getTranslationY(), previewEnd = translationToRow(host, preview, targetY);
        final boolean anchored = anchor != null && !anchor.isEmpty() && preview.getParent() instanceof View
                && preview.getWidth() > 0 && preview.getHeight() > 0;
        final float startX = preview.getTranslationX(), startScaleX = preview.getScaleX(), startScaleY = preview.getScaleY();
        final int[] origin = new int[2];
        if (anchored) ((View) preview.getParent()).getLocationOnScreen(origin);
        final float endX = anchored ? anchor.left - origin[0] - preview.getLeft() : startX;
        final float endY = anchored ? anchor.top - origin[1] - preview.getTop() : previewEnd;
        final float endScaleX = anchored ? anchor.width() / preview.getWidth() : startScaleX;
        final float endScaleY = anchored ? anchor.height() / preview.getHeight() : startScaleY;
        if (anchored) {
            preview.setPivotX(0f);
            preview.setPivotY(0f);
        }
        final int surfaceAlpha = surface.getAlpha();
        int duration = OriGramSheetMotion.backCloseDuration(panel, panelEnd);
        // A dragged panel may already be outside the viewport, but the
        // preview and cover still need a short return, not a one-frame cut.
        duration = Math.max(90, duration);
        background.animateProgress(duration, p -> {
            panel.setTranslationY(lerp(panelStart, panelEnd, p));
            panel.setAlpha(panelAlpha * (1f - p));
            preview.setTranslationY(lerp(previewStart, endY, p));
            if (anchored) {
                preview.setTranslationX(lerp(startX, endX, p));
                preview.setScaleX(lerp(startScaleX, endScaleX, p));
                preview.setScaleY(lerp(startScaleY, endScaleY, p));
            }
            preview.setAlpha(previewAlpha * (targetY < 0 && !anchored ? 1f - p : returnAlpha(p)));
            surface.setAlpha(Math.round(surfaceAlpha * (1f - p)));
        }, finish);
    }

    public static OriGramSheetMotion.BackMotion beginBack(View panel, OriGramPreviewBackground background,
                                                          java.util.function.BooleanSupplier commit) {
        if (panel == null || !panel.isAttachedToWindow() || !panel.isShown() || panel.getHeight() <= 0) return null;
        final boolean opening = background != null && background.isAnimating();
        final float visibleY = panel.getTranslationY();
        if (opening) background.endFade();
        OriGramSheetMotion.BackMotion motion = OriGramSheetMotion.BackMotion.begin(panel, panel.getHeight(), null, null, commit);
        if (motion != null && opening) motion.fromOpening(visibleY, 0);
        return motion;
    }

    /** The weather preview has a different aspect ratio in its static card.
     * Keep its existing two-axis morph, on the shared normalized timeline. */
    public static void applyAnchor(View preview, View host, RectF anchor, float progress, float dragOffset, int[] origin) {
        float p = clamp(progress);
        if (anchor.isEmpty() || p >= 1f || preview.getWidth() <= 0 || preview.getHeight() <= 0) {
            preview.setTranslationX(0f);
            preview.setTranslationY(0f);
            preview.setScaleX(1f);
            preview.setScaleY(1f);
            preview.setAlpha(1f);
            return;
        }
        host.getLocationOnScreen(origin);
        float x = anchor.left - origin[0] - preview.getLeft();
        float y = anchor.top - origin[1] - preview.getTop();
        preview.setPivotX(0f);
        preview.setPivotY(0f);
        preview.setTranslationX(x * (1f - p));
        preview.setTranslationY(y * (1f - p) + dragOffset * p);
        preview.setScaleX(lerp(anchor.width() / preview.getWidth(), 1f, p));
        preview.setScaleY(lerp(anchor.height() / preview.getHeight(), 1f, p));
        preview.setAlpha(Math.min(1f, p * 3f));
    }
}
