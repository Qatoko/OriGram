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

    public void setPressed(boolean value) {
        if (pressed == value) return;
        pressed = value;
        if (animator != null) animator.cancel();
        if (!owner.isAttachedToWindow() || !owner.isShown()) {
            progress = value ? 1f : 0f;
            owner.invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(progress, value ? 1f : 0f);
        animator.setDuration(value ? 100L : 200L);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> {
            progress = (Float) a.getAnimatedValue();
            owner.invalidate();
        });
        animator.start();
    }

    public void reset() {
        if (animator != null) animator.cancel();
        animator = null;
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
