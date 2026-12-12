package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import androidx.core.widget.NestedScrollView;
import org.telegram.messenger.AndroidUtilities;

/** Shared motion for OriGram's opt-in sheets. Ordinary Telegram sheets are unchanged. */
public final class OriGramSheetMotion {
    private OriGramSheetMotion() {}

    public static final int HEIGHT_DURATION = 240;
    public static final int NATIVE_SHEET_CORNER_DP = 24;

    public static void drawHandle(Canvas canvas, Paint paint, float center, float top, int color, int alpha) {
        final int half = AndroidUtilities.dp(16);
        final int radius = AndroidUtilities.dp(2);
        paint.setColor(color);
        paint.setAlpha(alpha);
        canvas.drawRoundRect(center - half, top, center + half, top + AndroidUtilities.dp(4), radius, radius, paint);
    }

    /** A lightweight opaque-surface highlight, no backdrop capture or blur. */
    public static final class TopRim {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float oldWidth = -1f, oldRadius = -1f;
        private int oldColor;
        private boolean oldNativeShape;

        // sheet_shadow_round.9.png has a fixed 24 dp corner on its body,
        // outside the nine-patch's shadow padding. Attach sheets use the
        // same curve with a radius animated towards zero at full height.
        public void drawNativeSheet(Canvas canvas, float left, float top, float right, int surfaceColor) {
            draw(canvas, left, top, right, AndroidUtilities.dpf2(NATIVE_SHEET_CORNER_DP), surfaceColor, 1f, true);
        }

        public void draw(Canvas canvas, float left, float top, float right,
                         float radius, int surfaceColor, float opacity) {
            draw(canvas, left, top, right, radius, surfaceColor, opacity, true);
        }

        private void draw(Canvas canvas, float left, float top, float right,
                          float radius, int surfaceColor, float opacity, boolean nativeShape) {
            if (opacity <= .001f || right <= left) return;
            final float stroke = Math.max(1f, AndroidUtilities.dpf2(.65f));
            final float width = right - left;
            final float r = Math.max(stroke, Math.min(radius, width / 2f));
            final float fade = nativeShape ? r + AndroidUtilities.dp(12) : Math.max(r + stroke, AndroidUtilities.dp(28));
            final boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(surfaceColor | 0xff000000) > .55;
            final int edge = light ? 0x30000000 : 0x40ffffff;
            if (width != oldWidth || r != oldRadius || edge != oldColor || nativeShape != oldNativeShape) {
                oldWidth = width;
                oldRadius = r;
                oldColor = edge;
                oldNativeShape = nativeShape;
                final float half = stroke / 2f;
                path.rewind();
                path.moveTo(half, fade);
                path.lineTo(half, r);
                if (nativeShape) {
                    // Follow the broader rounded nine-patch, rather than the
                    // tighter quadratic curve used by the attachment chrome.
                    final float k = (r - half) * .5f;
                    path.cubicTo(half, r - k, r - k, half, r, half);
                    path.lineTo(width - r, half);
                    path.cubicTo(width - r + k, half, width - half, r - k, width - half, r);
                } else {
                    path.quadTo(half, half, r, half);
                    path.lineTo(width - r, half);
                    path.quadTo(width - half, half, width - half, r);
                }
                path.lineTo(width - half, fade);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setShader(new LinearGradient(0f, 0f, 0f, fade,
                        new int[]{edge, (edge & 0x00ffffff) | (Color.alpha(edge) / 2 << 24), edge & 0x00ffffff},
                        new float[]{0f, .43f, 1f}, Shader.TileMode.CLAMP));
            }
            paint.setAlpha(Math.round(255f * Math.min(1f, opacity)));
            canvas.save();
            canvas.translate(left, top);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Project a short, bounded deceleration in the direction of the finger. */
    public static float projectedTravel(float velocity) {
        if (Math.abs(velocity) < AndroidUtilities.dp(180)) return 0f;
        return clamp(velocity * 0.13f, -AndroidUtilities.dp(320), AndroidUtilities.dp(320));
    }

    /** Attachment panels travel freely between the two real height limits.
     * A decisive flick reaches the corresponding end even on tall screens. */
    public static float attachmentTravel(float velocity, float range) {
        final float speed = Math.abs(velocity);
        if (speed < AndroidUtilities.dp(100) || range <= 0f) return 0f;
        if (speed >= AndroidUtilities.dp(1650)) return Math.signum(velocity) * range;
        return Math.signum(velocity) * Math.min(range,
                speed * .23f + speed * speed / Math.max(1f, AndroidUtilities.dp(6500)));
    }

    public static int attachmentFlingDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        final float speed = Math.max(AndroidUtilities.dp(220), Math.abs(velocity));
        // A longer, gentler coast; avoid the abrupt 280 ms ceiling.
        return Math.round(clamp(2500f * distance / speed, 180f, 680f));
    }

    /** Locate the innermost scrolling surface under a sheet-body gesture. */
    public static View scrollTargetAt(View view, float rawX, float rawY) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        if (rawX < location[0] || rawY < location[1]
                || rawX >= location[0] + view.getWidth()
                || rawY >= location[1] + view.getHeight()) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View target = scrollTargetAt(group.getChildAt(i), rawX, rawY);
                if (target != null) return target;
            }
        }
        if (view instanceof ScrollView || view instanceof NestedScrollView
                || view instanceof androidx.recyclerview.widget.RecyclerView
                || view instanceof android.widget.AbsListView
                || view.canScrollVertically(-1) || view.canScrollVertically(1)) return view;
        return null;
    }

    public static final int BODY_WAIT = 0, BODY_CONTENT = 1, BODY_REBASE = 2, BODY_SHEET = 3;

    /** Scroll to the top first, then hand the downward drag to the sheet. */
    public static int bodyDragDecision(View scroll, float dx, float dy, int slop) {
        if (Math.abs(dx) > slop && Math.abs(dx) >= Math.abs(dy)) return BODY_CONTENT;
        if (dy > 0 && scroll != null && scroll.canScrollVertically(-1)) return BODY_REBASE;
        if (dy > slop && dy > Math.abs(dx)) return BODY_SHEET;
        if (dy < -slop) return BODY_CONTENT;
        return BODY_WAIT;
    }

    public static float dismissThreshold(int height) {
        return Math.max(AndroidUtilities.dp(32), Math.min(AndroidUtilities.dp(52), height * .18f));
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

    public static class AnimatedScrollView extends ScrollView {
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
