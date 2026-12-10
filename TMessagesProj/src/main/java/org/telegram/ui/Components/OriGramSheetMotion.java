package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.ScrollView;
import androidx.core.widget.NestedScrollView;
import org.telegram.messenger.AndroidUtilities;

/** Shared motion for OriGram's opt-in sheets. Ordinary Telegram sheets are unchanged. */
public final class OriGramSheetMotion {
    private OriGramSheetMotion() {}

    public static final int HEIGHT_DURATION = 240;

    public static void drawHandle(Canvas canvas, Paint paint, float center, float top, int color, int alpha) {
        final int half = AndroidUtilities.dp(16);
        final int radius = AndroidUtilities.dp(2);
        paint.setColor(color);
        paint.setAlpha(alpha);
        canvas.drawRoundRect(center - half, top, center + half, top + AndroidUtilities.dp(4), radius, radius, paint);
    }

    /** Wavy handle identifies an additional panel that blocks the screen below it. */
    public static void drawModalHandle(Canvas canvas, Paint paint, float center, float top, int color, int alpha) {
        final float half = AndroidUtilities.dp(16);
        final float amp = AndroidUtilities.dp(2);
        final float y = top + AndroidUtilities.dp(2);
        final android.graphics.Path path = new android.graphics.Path();
        path.moveTo(center - half, y);
        path.cubicTo(center - half * .67f, y - amp * 1.8f,
                center - half * .33f, y - amp * 1.8f, center, y);
        path.cubicTo(center + half * .33f, y + amp * 1.8f,
                center + half * .67f, y + amp * 1.8f, center + half, y);
        paint.setColor(color);
        paint.setAlpha(alpha);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(AndroidUtilities.dp(3));
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Project a short, bounded deceleration in the direction of the finger. */
    public static float projectedTravel(float velocity) {
        if (Math.abs(velocity) < AndroidUtilities.dp(180)) return 0f;
        return clamp(velocity * 0.13f, -AndroidUtilities.dp(320), AndroidUtilities.dp(320));
    }

    public static boolean shouldDismiss(float offset, float vx, float vy, float threshold) {
        final float vertical = Math.abs(vy) > Math.abs(vx) ? vy : 0f;
        if (vertical < -AndroidUtilities.dp(700)) return false;
        return offset + projectedTravel(vertical) >= threshold;
    }

    public static int settleDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        float speed = Math.max(AndroidUtilities.dp(650), Math.abs(velocity));
        return Math.round(clamp(1000f * distance / speed, 120f, 280f));
    }

    public static int flingDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        return Math.round(clamp(2000f * distance / Math.max(AndroidUtilities.dp(180), Math.abs(velocity)), 100f, 280f));
    }

    /** The measured height, not the translation, changes with the content. */
    private static final class HeightMotion {
        private ValueAnimator animator;
        private int target = -1, displayed = -1, previousWidthSpec, previousHeightSpec;

        int measure(View view, int widthSpec, int heightSpec, int natural) {
            boolean sameConstraints = previousWidthSpec == widthSpec && previousHeightSpec == heightSpec;
            previousWidthSpec = widthSpec;
            previousHeightSpec = heightSpec;
            if (target < 0 || !sameConstraints || !view.isLaidOut() || !view.isShown()
                    || View.MeasureSpec.getMode(heightSpec) == View.MeasureSpec.EXACTLY) {
                reset();
                return target = displayed = natural;
            }
            if (target != natural) {
                if (animator != null) animator.cancel();
                target = natural;
                animator = ValueAnimator.ofInt(displayed, target);
                animator.setDuration(HEIGHT_DURATION);
                animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                animator.addUpdateListener(animation -> {
                    int next = (Integer) animation.getAnimatedValue();
                    if (next != displayed) {
                        displayed = next;
                        view.requestLayout();
                    }
                });
                animator.start();
            }
            return View.MeasureSpec.getMode(heightSpec) == View.MeasureSpec.AT_MOST
                    ? Math.min(displayed, View.MeasureSpec.getSize(heightSpec)) : displayed;
        }

        void reset() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            target = displayed = -1;
        }
    }

    public static final class AnimatedScrollView extends ScrollView {
        private final HeightMotion heightMotion = new HeightMotion();
        public AnimatedScrollView(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (heightMotion != null) setMeasuredDimension(getMeasuredWidth(),
                    heightMotion.measure(this, widthSpec, heightSpec, getMeasuredHeight()));
        }
        @Override protected void onDetachedFromWindow() {
            heightMotion.reset();
            super.onDetachedFromWindow();
        }
    }

    public static final class AnimatedNestedScrollView extends NestedScrollView {
        private final HeightMotion heightMotion = new HeightMotion();
        public AnimatedNestedScrollView(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (heightMotion != null) setMeasuredDimension(getMeasuredWidth(),
                    heightMotion.measure(this, widthSpec, heightSpec, getMeasuredHeight()));
        }
        @Override protected void onDetachedFromWindow() {
            heightMotion.reset();
            super.onDetachedFromWindow();
        }
    }
}
