package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.HapticFeedbackConstants;
import org.telegram.messenger.OriGramSwipeCompletion;

import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Shared message-swipe indicator used by real chats and local settings previews. */
public final class OriGramMessageSwipeIndicator {
    private final Runnable invalidator;

    public OriGramMessageSwipeIndicator(Runnable invalidator) {
        this.invalidator = invalidator;
        for (Paint paint : new Paint[]{outlineActionBackgroundPaint, outlineActionBackgroundDarkenPaint}) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(AndroidUtilities.dp(2));
        }
    }

    private void invalidate() {
        invalidator.run();
    }

    public static float clampOffset(float raw, int direction) {
        return direction * Math.max(0f, Math.min(AndroidUtilities.dp(50), direction * raw));
    }

    public static float releasePeak(float from, int direction, boolean committed) {
        return committed && Math.abs(from) < AndroidUtilities.dp(50)
                ? direction * AndroidUtilities.dp(50) : 0f;
    }

    public static int releaseDuration(float peak) {
        return peak == 0f ? 180 : 260;
    }

    public static float releaseOffset(float from, float peak, float elapsedMs) {
        if (peak != 0f && elapsedMs < 80f) {
            return from + (peak - from) * AndroidUtilities.decelerateInterpolator.getInterpolation(elapsedMs / 80f);
        }
        float t = Math.max(0f, Math.min(1f, (elapsedMs - (peak == 0f ? 0f : 80f)) / 180f));
        return (peak == 0f ? from : peak) * (1f - AndroidUtilities.decelerateInterpolator.getInterpolation(t));
    }

    private static final float springMultiplier = 2000f;

    private Paint outlineActionBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint outlineActionBackgroundDarkenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private FloatValueHolder slidingDrawableVisibilityProgress = new FloatValueHolder(0);
    private SpringAnimation slidingDrawableVisibilitySpring = new SpringAnimation(slidingDrawableVisibilityProgress)
            .setMinValue(0f)
            .setMaxValue(springMultiplier)
            .setSpring(new SpringForce(0)
                    .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                    .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY))
            .addUpdateListener((animation, value, velocity) -> invalidate());
    private FloatValueHolder slidingFillProgress = new FloatValueHolder(0);
    private SpringAnimation slidingFillProgressSpring = new SpringAnimation(slidingFillProgress)
            .setMinValue(0f)
            .setSpring(new SpringForce(0)
                    .setStiffness(400f)
                    .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY))
            .addUpdateListener((animation, value, velocity) -> invalidate());
    private FloatValueHolder slidingOuterRingProgress = new FloatValueHolder(0);
    private SpringAnimation slidingOuterRingSpring = new SpringAnimation(slidingOuterRingProgress)
            .setMinValue(0f)
            .setSpring(new SpringForce(0)
                    .setStiffness(200f)
                    .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY))
            .addUpdateListener((animation, value, velocity) -> invalidate());
    private float slidingCompletionTarget, slidingVisibilityTarget;
    private float returningFill;
    private final OriGramSwipeCompletion completion = new OriGramSwipeCompletion();
    private boolean pendingPulse;

    /** Raw input decides confirmation; the visual follower may still be catching up. */
    public float updateDrag(float offset, int direction, View host) {
        final float threshold = AndroidUtilities.dp(50);
        final float distance = Math.max(0f, direction * offset);
        if (completion.update(distance, threshold, AndroidUtilities.dpf2(2f))) {
            pendingPulse = true;
            try {
                host.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            } catch (Exception ignored) {}
            invalidate();
        } else if (!completion.isComplete()) {
            pendingPulse = false;
        }
        // Hold the visual completion through the small noise band only.
        return direction * (completion.isComplete() ? threshold : Math.min(distance, threshold));
    }

    public boolean isDragComplete() { return completion.isComplete(); }

    public void cancelPendingPulse() { pendingPulse = false; }

    public void reset() {
        slidingDrawableVisibilitySpring.cancel();
        slidingDrawableVisibilitySpring.getSpring().setFinalPosition(0f);
        slidingDrawableVisibilityProgress.setValue(0f);
        slidingFillProgressSpring.cancel();
        slidingFillProgressSpring.getSpring().setFinalPosition(0f);
        slidingFillProgress.setValue(0f);
        slidingOuterRingSpring.cancel();
        slidingOuterRingSpring.getSpring().setFinalPosition(0f);
        slidingOuterRingProgress.setValue(0f);
        slidingCompletionTarget = slidingVisibilityTarget = returningFill = 0f;
        completion.reset();
        pendingPulse = false;
    }
    private Path path = new Path();

    public void draw(Canvas canvas, float translationX, int direction, boolean outgoing, int width, float hostY, float y, Paint chatActionBackgroundPaint, boolean gradient, boolean isDark, Drawable replyIconDrawable) {
        if (direction == 0 || replyIconDrawable == null) return;
        Paint chatActionBackgroundDarkenPaint = Theme.chat_actionBackgroundGradientDarkenPaint;
        if (outlineActionBackgroundPaint.getColor() != chatActionBackgroundPaint.getColor()) {
            outlineActionBackgroundPaint.setColor(chatActionBackgroundPaint.getColor());
        }
        if (outlineActionBackgroundDarkenPaint.getColor() != chatActionBackgroundDarkenPaint.getColor()) {
            outlineActionBackgroundDarkenPaint.setColor(chatActionBackgroundDarkenPaint.getColor());
        }
        if (outlineActionBackgroundPaint.getShader() != chatActionBackgroundPaint.getShader()) {
            outlineActionBackgroundPaint.setShader(chatActionBackgroundPaint.getShader());
        }
        if (outlineActionBackgroundDarkenPaint.getShader() != chatActionBackgroundDarkenPaint.getShader()) {
            outlineActionBackgroundDarkenPaint.setShader(chatActionBackgroundDarkenPaint.getShader());
        }

        int wasDarkenColor = outlineActionBackgroundDarkenPaint.getColor();

        float gestureDistance = Math.max(0f, direction * translationX);
        final float start = AndroidUtilities.dp(20);
        final float threshold = AndroidUtilities.dp(50);
        float progress = androidx.core.math.MathUtils.clamp((gestureDistance - start)
                / Math.max(1f, threshold - start), 0f, 1f);
        // Use the same threshold for the arc and the completion pulse.
        // Never run the completion springs backwards: that draws a second
        // ring over the primary arc after the finger has reversed.
        boolean complete = gestureDistance >= threshold;
        float completionTarget = complete ? springMultiplier : 0f;
        if (slidingCompletionTarget != completionTarget) {
            slidingCompletionTarget = completionTarget;
            if (complete) {
                returningFill = 0f;
                slidingFillProgressSpring.animateToFinalPosition(springMultiplier);
            } else {
                returningFill = Math.min(1f, Math.max(0f, slidingFillProgress.getValue() / springMultiplier));
                slidingFillProgressSpring.cancel();
                slidingFillProgressSpring.getSpring().setFinalPosition(0f);
                slidingFillProgress.setValue(0f);
                slidingOuterRingSpring.cancel();
                slidingOuterRingSpring.getSpring().setFinalPosition(0f);
                slidingOuterRingProgress.setValue(0f);
            }
        }
        // A new raw crossing can occur while the smoothed offset is still
        // close to its previous peak. Restart the ring independently of the
        // drawn fill transition; do not require a second visual threshold crossing.
        if (complete && pendingPulse) {
            pendingPulse = false;
            slidingOuterRingSpring.cancel();
            slidingOuterRingSpring.getSpring().setFinalPosition(0f);
            slidingOuterRingProgress.setValue(0f);
            slidingOuterRingSpring.animateToFinalPosition(springMultiplier);
        }
        // The completed disc opens over the first 4dp of reverse travel,
        // without waiting for a spring or reappearing on a partial reversal.
        float fillProgress;
        if (complete) {
            fillProgress = Math.max(0f, slidingFillProgress.getValue() / springMultiplier);
        } else {
            returningFill = Math.min(returningFill, Math.max(0f,
                    1f - (threshold - gestureDistance) / Math.max(1f, AndroidUtilities.dp(4))));
            fillProgress = returningFill;
        }
        // Round stroke caps can visually close a nearly complete circle.
        // Leave a visible opening until the real threshold is reached.
        float arcSweep = complete ? 360f : Math.min(345f, 360f * progress);
        float endVisibleValue = gestureDistance >= AndroidUtilities.dp(20) ? springMultiplier : 0f;
        if (slidingVisibilityTarget != endVisibleValue) {
            slidingVisibilityTarget = endVisibleValue;
            slidingDrawableVisibilitySpring.animateToFinalPosition(endVisibleValue);
        }

        float iconProgress = slidingDrawableVisibilityProgress.getValue() / springMultiplier;
        float x = direction > 0
                ? translationX * (!outgoing ? 0.5f : 1f)
                : width + translationX * (outgoing ? 0.5f : 1f);
        float scale = iconProgress * Math.max(1f, fillProgress);
        float solidFill = Math.min(1f, fillProgress);

        if (iconProgress != 0) {
            AndroidUtilities.rectTmp.set((int) (x - AndroidUtilities.dp(16) * scale + outlineActionBackgroundPaint.getStrokeWidth() / 2f), (int) (y - AndroidUtilities.dp(16) * scale + outlineActionBackgroundPaint.getStrokeWidth() / 2f), (int) (x + AndroidUtilities.dp(16) * scale - outlineActionBackgroundPaint.getStrokeWidth() / 2f), (int) (y + AndroidUtilities.dp(16) * scale - outlineActionBackgroundPaint.getStrokeWidth() / 2f));
            Theme.applyServiceShaderMatrix(width, AndroidUtilities.displaySize.y, 0, hostY + AndroidUtilities.rectTmp.top);
            if (!complete || solidFill < 1f) {
                // A returning arc must remain visible even if the fill spring
                // still has a large value. Do not mask it with that spring.
                float arcAlpha = iconProgress * (complete ? 1f - solidFill : 1f);
                int outlineAlpha = outlineActionBackgroundPaint.getAlpha();
                outlineActionBackgroundPaint.setAlpha((int) (outlineAlpha * arcAlpha));
                canvas.drawArc(AndroidUtilities.rectTmp, -90, arcSweep, false, outlineActionBackgroundPaint);
                outlineActionBackgroundPaint.setAlpha(outlineAlpha);

                if (gradient) {
                    outlineAlpha = outlineActionBackgroundDarkenPaint.getAlpha();
                    if (isDark) {
                        outlineActionBackgroundDarkenPaint.setColor(Color.WHITE);
                    }
                    outlineActionBackgroundDarkenPaint.setAlpha((int) (outlineAlpha * arcAlpha));
                    canvas.drawArc(AndroidUtilities.rectTmp, -90, arcSweep, false, outlineActionBackgroundDarkenPaint);
                    outlineActionBackgroundDarkenPaint.setAlpha(outlineAlpha);
                }
            }
        }
        AndroidUtilities.rectTmp.set((int) (x - AndroidUtilities.dp(16) * scale), (int) (y - AndroidUtilities.dp(16) * scale), (int) (x + AndroidUtilities.dp(16) * scale), (int) (y + AndroidUtilities.dp(16) * scale));
        Theme.applyServiceShaderMatrix(width, AndroidUtilities.displaySize.y, 0, hostY + AndroidUtilities.rectTmp.top);
        path.rewind();
        path.addRoundRect(AndroidUtilities.rectTmp, AndroidUtilities.dp(16) * scale, AndroidUtilities.dp(16) * scale, Path.Direction.CW);

        // Only a completed gesture earns the solid disc. A partially open
        // indicator gets a faint background, not a second full circle.
        float discAlpha = iconProgress * (0.12f * progress + 0.88f * solidFill);
        int wasAlpha = chatActionBackgroundPaint.getAlpha();
        chatActionBackgroundPaint.setAlpha((int) (discAlpha * wasAlpha));
        canvas.drawPath(path, chatActionBackgroundPaint);
        chatActionBackgroundPaint.setAlpha(wasAlpha);

        if (gradient) {
            wasAlpha = Theme.chat_actionBackgroundGradientDarkenPaint.getAlpha();
            if (isDark) {
                Theme.chat_actionBackgroundGradientDarkenPaint.setColor(Color.WHITE);
            }
            Theme.chat_actionBackgroundGradientDarkenPaint.setAlpha((int) (discAlpha * wasAlpha));
            canvas.drawPath(path, Theme.chat_actionBackgroundGradientDarkenPaint);
            Theme.chat_actionBackgroundGradientDarkenPaint.setAlpha(wasAlpha);
        }

        // The extra ring is exclusively a threshold confirmation pulse.
        // During partial travel there is exactly one progress contour.
        float outerRingProgress = slidingOuterRingProgress.getValue() / springMultiplier;
        if (complete && outerRingProgress > 0f && outerRingProgress < 1f) {
            float outScale = 1f + outerRingProgress;

            float wasWidth = outlineActionBackgroundPaint.getStrokeWidth();
            float ringWidth = (1f - outerRingProgress) * wasWidth;
            if (ringWidth != 0f) {
                AndroidUtilities.rectTmp.set((int) (x - AndroidUtilities.dp(16) * outScale + ringWidth), (int) (y - AndroidUtilities.dp(16) * outScale + ringWidth), (int) (x + AndroidUtilities.dp(16) * outScale - ringWidth), (int) (y + AndroidUtilities.dp(16) * outScale - ringWidth));
                Theme.applyServiceShaderMatrix(width, AndroidUtilities.displaySize.y, 0, hostY + AndroidUtilities.rectTmp.top);

                wasAlpha = outlineActionBackgroundPaint.getAlpha();
                outlineActionBackgroundPaint.setAlpha((int) (wasAlpha * iconProgress * progress * progress));

                outlineActionBackgroundPaint.setStrokeWidth(ringWidth);
                canvas.drawArc(AndroidUtilities.rectTmp, -90, 360f, false, outlineActionBackgroundPaint);
                outlineActionBackgroundPaint.setStrokeWidth(wasWidth);

                outlineActionBackgroundPaint.setAlpha(wasAlpha);

                if (gradient) {
                    wasAlpha = outlineActionBackgroundDarkenPaint.getAlpha();
                    if (isDark) {
                        outlineActionBackgroundDarkenPaint.setColor(Color.WHITE);
                    }
                    outlineActionBackgroundDarkenPaint.setAlpha((int) (wasAlpha * iconProgress * progress * progress));

                    outlineActionBackgroundDarkenPaint.setStrokeWidth(ringWidth);
                    canvas.drawArc(AndroidUtilities.rectTmp, -90, 360f, false, outlineActionBackgroundDarkenPaint);
                    outlineActionBackgroundDarkenPaint.setStrokeWidth(wasWidth);
                    outlineActionBackgroundDarkenPaint.setAlpha(wasAlpha);
                }
            }
        }

        int alpha = (int) (iconProgress * 0xFF);
        replyIconDrawable.setAlpha(alpha);
        replyIconDrawable.setBounds((int) (x - replyIconDrawable.getIntrinsicWidth() / 2 * scale), (int) (y - replyIconDrawable.getIntrinsicHeight() / 2 * scale), (int) (x + replyIconDrawable.getIntrinsicWidth() / 2 * scale), (int) (y + replyIconDrawable.getIntrinsicHeight() / 2 * scale));
        replyIconDrawable.draw(canvas);
        replyIconDrawable.setAlpha(255);

        outlineActionBackgroundDarkenPaint.setColor(wasDarkenColor);
        chatActionBackgroundDarkenPaint.setColor(wasDarkenColor);
    }

}
