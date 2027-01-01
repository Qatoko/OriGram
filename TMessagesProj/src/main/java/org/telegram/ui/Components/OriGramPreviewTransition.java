package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.function.BooleanSupplier;

/** One transition clock for all inline preview editors, including live weather. */
public final class OriGramPreviewTransition {
    private OriGramPreviewTransition() {}

    /**
     * Let measure/layout and the first traversal complete before starting a clock.
     * The deadline is a fallback for windows which do not dispatch a pre-draw,
     * not an extra delay on the normal path. Callers own transition validity.
     */
    public static Runnable afterFirstFrame(View host, Runnable start) {
        final class Gate implements Runnable {
            androidx.core.view.OneShotPreDrawListener listener;
            boolean finished;

            void arm() {
                if (host.isAttachedToWindow()) {
                    listener = androidx.core.view.OneShotPreDrawListener.add(host, () -> {
                        listener = null;
                        if (!finished) host.postOnAnimation(this);
                    });
                    host.invalidate();
                } else {
                    host.postOnAnimation(this);
                }
                org.telegram.messenger.AndroidUtilities.runOnUIThread(this, 120);
            }

            void cancel() {
                if (finished) return;
                finished = true;
                if (listener != null) {
                    listener.removeListener();
                    listener = null;
                }
                host.removeCallbacks(this);
                org.telegram.messenger.AndroidUtilities.cancelRunOnUIThread(this);
            }

            @Override public void run() {
                if (finished) return;
                cancel();
                start.run();
            }
        }
        Gate gate = new Gate();
        gate.arm();
        return gate::cancel;
    }

    public static final int OPEN_DURATION = 300;
    /** Local artwork and labels use the same short transition as preview changes. */
    public static final long CONTENT_DURATION = 180L;
    /** Settings state colors use a slightly slower, symmetric easing. */
    public static final long STATE_DURATION = 220L;
    private static final int MIN_CLOSE_DURATION = 220;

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

    public static ValueAnimator contentAnimator(float from, float to) {
        return progressAnimator(from, to, CONTENT_DURATION);
    }

    public static ValueAnimator stateAnimator(float from, float to) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(STATE_DURATION);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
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
        panel.animate().cancel();
        preview.animate().cancel();
        if (panel instanceof OriGramPreviewEditor.Panel) {
            OriGramPreviewEditor.Panel editorPanel = (OriGramPreviewEditor.Panel) panel;
            editorPanel.cancelPositionSettle();
            editorPanel.setTranslationChanged(null);
            editorPanel.setOpeningTransition(true);
        }
        panel.setAlpha(0f);
        preview.setAlpha(0f);
        background.awaitOpeningLayout(host, () -> {
            if (!valid.getAsBoolean()) return;
            final float panelStart = panel.getHeight();
            // Enter from the same upper boundary used by close and predictive Back.
            final float previewStart = previewExitY(host, preview);
            panel.setTranslationY(panelStart);
            preview.setTranslationY(previewStart);
            // Touch cannot compete with the opening animator. System Back
            // can still take it over via beginBack, even mid-transition.
            background.animateOpeningProgress(host, OPEN_DURATION, p -> {
                if (!valid.getAsBoolean()) return;
                panel.setTranslationY(lerp(panelStart, 0f, p));
                panel.setAlpha(p);
                preview.setTranslationY(lerp(previewStart, 0f, p));
                preview.setAlpha(p);
                surface.setAlpha(Math.round(255f * p));
            }, () -> {
                if (!valid.getAsBoolean()) return;
                if (panel instanceof OriGramPreviewEditor.Panel) {
                    OriGramPreviewEditor.Panel editorPanel = (OriGramPreviewEditor.Panel) panel;
                    editorPanel.setOpeningTransition(false);
                    bindPanelMotion(host, editorPanel, preview);
                }
                finish.run();
            });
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
        if (!host.isAttachedToWindow() || panel.getHeight() <= 0
                || panel.getAlpha() == 0f && preview.getAlpha() == 0f && surface.getAlpha() == 0) {
            // Nothing has appeared yet. Do not spend a full close animation
            // on an invisible editor or on a host that has already gone away.
            background.cancelFade();
            finish.run();
            return;
        }
        final float panelStart = panel.getTranslationY(), panelEnd = panel.getHeight();
        final float panelAlpha = panel.getAlpha(), previewAlpha = preview.getAlpha();
        final float previewStart = preview.getTranslationY(), previewEnd = previewExitY(host, preview);
        final int surfaceAlpha = surface.getAlpha();
        // A quick drag or predictive Back may leave very little panel travel.
        // Keep a perceptible return transition for the remaining preview and
        // cover, and avoid the opening curve which spends most of its travel
        // in the first few frames.
        float remaining = clamp((panelEnd - panelStart) / Math.max(1f, panelEnd));
        int duration = Math.round(lerp(MIN_CLOSE_DURATION, OPEN_DURATION, remaining));
        background.animateProgress(duration, CubicBezierInterpolator.EASE_OUT, p -> {
            float contentAlpha = 1f - p * p;
            panel.setTranslationY(lerp(panelStart, panelEnd, p));
            panel.setAlpha(panelAlpha * contentAlpha);
            preview.setTranslationY(lerp(previewStart, previewEnd, p));
            preview.setAlpha(previewAlpha * contentAlpha);
            surface.setAlpha(Math.round(surfaceAlpha * (1f - p)));
        }, finish);
    }

    public static OriGramSheetMotion.BackMotion beginBack(View panel, OriGramPreviewBackground background,
                                                          java.util.function.BooleanSupplier commit) {
        if (panel == null || !panel.isAttachedToWindow() || !panel.isShown() || panel.getHeight() <= 0) return null;
        if (background != null && !background.completeOpeningLayout()) return null;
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
