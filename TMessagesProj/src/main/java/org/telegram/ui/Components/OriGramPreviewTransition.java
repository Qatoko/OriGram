package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.function.BooleanSupplier;

/** One transition clock for all inline preview editors, including live weather. */
public final class OriGramPreviewTransition {
    private OriGramPreviewTransition() {}

    public static final int OPEN_DURATION = 300;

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
        background.bindPreview(host, preview);
        if (panel instanceof OriGramPreviewEditor.Panel) {
            OriGramPreviewEditor.Panel editorPanel = (OriGramPreviewEditor.Panel) panel;
            editorPanel.setTranslationChanged(null);
            editorPanel.setOpeningTransition(true);
        }
        panel.setAlpha(0f);
        preview.setAlpha(0f);
        host.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                                                 int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (host.getHeight() == 0) return;
                host.removeOnLayoutChangeListener(this);
                if (!valid.getAsBoolean()) return;
                final float panelStart = panel.getHeight();
                // Enter from the same upper boundary used by close and predictive Back.
                final float previewStart = previewExitY(host, preview);
                panel.setTranslationY(panelStart);
                preview.setTranslationY(previewStart);
                // Touch cannot compete with the opening animator. System Back
                // can still take it over via beginBack, even mid-transition.
                background.animateProgress(OPEN_DURATION, p -> {
                    if (!valid.getAsBoolean()) return;
                    panel.setTranslationY(lerp(panelStart, 0f, p));
                    panel.setAlpha(p);
                    preview.setTranslationY(lerp(previewStart, 0f, p));
                    preview.setAlpha(p);
                    surface.setAlpha(Math.round(255f * p));
                }, () -> {
                    if (panel instanceof OriGramPreviewEditor.Panel) {
                        OriGramPreviewEditor.Panel editorPanel = (OriGramPreviewEditor.Panel) panel;
                        editorPanel.setOpeningTransition(false);
                        if (valid.getAsBoolean()) bindPanelMotion(host, editorPanel, preview);
                    }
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
        if (panel instanceof OriGramPreviewEditor.Panel) {
            OriGramPreviewEditor.Panel editorPanel = (OriGramPreviewEditor.Panel) panel;
            editorPanel.cancelPositionSettle();
            editorPanel.setTranslationChanged(null);
        } else {
            panel.animate().cancel();
        }
        preview.animate().cancel();
        final float panelStart = panel.getTranslationY(), panelEnd = panel.getHeight();
        final float panelAlpha = panel.getAlpha(), previewAlpha = preview.getAlpha();
        final float previewStart = preview.getTranslationY(), previewEnd = previewExitY(host, preview);
        final int surfaceAlpha = surface.getAlpha();
        int duration = OriGramSheetMotion.backCloseDuration(panel, panelEnd);
        // A dragged panel may already be outside the viewport, but the
        // preview and cover still need a short exit, not a one-frame cut.
        duration = Math.max(90, duration);
        background.animateProgress(duration, p -> {
            panel.setTranslationY(lerp(panelStart, panelEnd, p));
            panel.setAlpha(panelAlpha * (1f - p));
            preview.setTranslationY(lerp(previewStart, previewEnd, p));
            preview.setAlpha(previewAlpha * (1f - p));
            surface.setAlpha(Math.round(surfaceAlpha * (1f - p)));
        }, finish);
    }

    public static OriGramSheetMotion.BackMotion beginBack(View panel, OriGramPreviewBackground background,
                                                          java.util.function.BooleanSupplier commit) {
        if (panel == null || !panel.isAttachedToWindow() || !panel.isShown() || panel.getHeight() <= 0) return null;
        final boolean opening = background != null && background.isAnimating();
        final float visibleY = panel.getTranslationY();
        if (opening) background.endFade();
        if (panel instanceof OriGramPreviewEditor.Panel) {
            ((OriGramPreviewEditor.Panel) panel).cancelPositionSettle();
        }
        OriGramSheetMotion.BackMotion motion = OriGramSheetMotion.BackMotion.begin(panel, panel.getHeight(), null, null, () -> {
            if (background != null) background.commitBack();
            return commit.getAsBoolean();
        });
        if (motion != null && opening) motion.fromOpening(visibleY, 0);
        return motion;
    }

    /** Both manual dragging and predictive Back use the actual sheet position.
     * Cache exit geometry per movement, not per frame, and reset at rest. */
    private static void bindPanelMotion(View host, OriGramPreviewEditor.Panel panel, View preview) {
        panel.setTranslationChanged(new Runnable() {
            private float exitY = Float.NaN;

            @Override public void run() {
                if (!preview.isAttachedToWindow()) return;
                float progress = clamp(panel.getTranslationY() / Math.max(1f, panel.getHeight()));
                if (progress <= 0f) {
                    preview.setTranslationY(0f);
                    exitY = Float.NaN;
                    return;
                }
                if (Float.isNaN(exitY)) exitY = previewExitY(host, preview);
                preview.setTranslationY(lerp(0f, exitY, progress));
            }
        });
    }

    /** Absolute translation that takes the current preview above its host. */
    private static float previewExitY(View host, View preview) {
        int[] origin = new int[2], position = new int[2];
        host.getLocationOnScreen(origin);
        preview.getLocationOnScreen(position);
        float bottom = position[1] + preview.getHeight() * Math.abs(preview.getScaleY());
        return preview.getTranslationY() - Math.max(0f, bottom - origin[1]);
    }
}
