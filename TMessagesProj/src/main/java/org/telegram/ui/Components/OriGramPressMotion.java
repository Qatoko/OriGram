package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Local artwork motion, independent of layout, hit targets and outer sheet morphs. */
public final class OriGramPressMotion {
    private final View owner;
    private ValueAnimator animator;
    private float progress;
    private boolean pressed;

    public OriGramPressMotion(View owner) {
        this.owner = owner;
    }

    /** Local feedback must not outlive the visible control or override system settings. */
    public static boolean canAnimate(View view) {
        return view.isAttachedToWindow() && view.isShown() && view.getWindowVisibility() == View.VISIBLE
                && (android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    private void cancelAnimation() {
        ValueAnimator old = animator;
        animator = null;
        if (old != null) old.cancel();
    }

    public void setPressed(boolean value) {
        if (pressed == value) return;
        pressed = value;
        cancelAnimation();
        if (!canAnimate(owner)) {
            progress = value ? 1f : 0f;
            owner.invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(progress, value ? 1f : 0f);
        animator.setDuration(value ? 100L : 200L);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> {
            if (animator != a) return;
            progress = (Float) a.getAnimatedValue();
            owner.invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (animator == animation) animator = null;
            }
        });
        animator.start();
    }

    public void reset() {
        cancelAnimation();
        pressed = false;
        progress = 0f;
        owner.invalidate();
    }

    public int begin(Canvas canvas, float amount) {
        int save = canvas.save();
        float scale = 1f - amount * progress;
        canvas.scale(scale, scale, owner.getWidth() / 2f, owner.getHeight() / 2f);
        return save;
    }

    public static class Text extends TextView {
        private final OriGramPressMotion motion = new OriGramPressMotion(this);
        public Text(Context context) { super(context); }
        @Override public void setPressed(boolean pressed) {
            super.setPressed(pressed);
            if (motion != null) motion.setPressed(pressed && isEnabled());
        }
        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            if (!enabled && motion != null) motion.reset();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }
        /** Rounded settings buttons opt in so the complete visual surface,
         * label and markers share one transform; layout and hit area stay fixed. */
        protected boolean pressWholeSurface() { return false; }
        @Override public void draw(Canvas canvas) {
            if (motion == null || !pressWholeSurface()) { super.draw(canvas); return; }
            int save = motion.begin(canvas, .045f);
            super.draw(canvas);
            canvas.restoreToCount(save);
        }
        @Override protected void onDraw(Canvas canvas) {
            if (motion == null || pressWholeSurface()) { super.onDraw(canvas); return; }
            int save = motion.begin(canvas, .045f);
            super.onDraw(canvas);
            canvas.restoreToCount(save);
        }
        @Override protected void onDetachedFromWindow() {
            motion.reset();
            super.onDetachedFromWindow();
        }
    }

    public static class Image extends ImageView {
        private final OriGramPressMotion motion = new OriGramPressMotion(this);
        public Image(Context context) { super(context); }
        @Override public void setPressed(boolean pressed) {
            super.setPressed(pressed);
            if (motion != null) motion.setPressed(pressed && isEnabled());
        }
        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            if (!enabled && motion != null) motion.reset();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }
        @Override protected void onDraw(Canvas canvas) {
            if (motion == null) { super.onDraw(canvas); return; }
            int save = motion.begin(canvas, .12f);
            super.onDraw(canvas);
            canvas.restoreToCount(save);
        }
        @Override protected void onDetachedFromWindow() {
            motion.reset();
            super.onDetachedFromWindow();
        }
    }

    public static class Frame extends FrameLayout {
        private final OriGramPressMotion motion = new OriGramPressMotion(this);
        public Frame(Context context) { super(context); }
        @Override public void setPressed(boolean pressed) {
            super.setPressed(pressed);
            if (motion != null) motion.setPressed(pressed && isEnabled());
        }
        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            if (!enabled && motion != null) motion.reset();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE && motion != null) motion.reset();
        }
        protected boolean pressWholeSurface() { return false; }
        @Override public void draw(Canvas canvas) {
            if (motion == null || !pressWholeSurface()) { super.draw(canvas); return; }
            int save = motion.begin(canvas, .045f);
            super.draw(canvas);
            canvas.restoreToCount(save);
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            if (motion == null || pressWholeSurface()) { super.dispatchDraw(canvas); return; }
            int save = motion.begin(canvas, .045f);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }
        @Override protected void onDetachedFromWindow() {
            motion.reset();
            super.onDetachedFromWindow();
        }
    }
}
