package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Vsync rendering with bounded, fixed-step simulation. Scenes own only local game state. */
final class OriGramGameView extends View implements Choreographer.FrameCallback {
    interface Scene {
        void step(float seconds);
        void draw(Canvas canvas, int width, int height, float interpolation);
        void tap(float x, float y, int width, int height);
    }

    private static final double STEP = 1.0 / 60.0;
    private static final int MAX_STEPS = 5;
    private final Scene scene;
    private boolean requested;
    private boolean scheduled;
    private long previousFrame;
    private double accumulator;
    private final int touchSlop;
    private float downX, downY;
    private boolean tapCandidate;

    OriGramGameView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClickable(true);
        setFocusable(true);
    }

    void setRunning(boolean running) {
        requested = running;
        if (!running) stopFrames();
        else scheduleFrame();
    }

    private void scheduleFrame() {
        if (requested && isAttachedToWindow() && !scheduled) {
            scheduled = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private void stopFrames() {
        if (scheduled) Choreographer.getInstance().removeFrameCallback(this);
        scheduled = false;
        previousFrame = 0;
        tapCandidate = false;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scheduleFrame();
    }

    @Override protected void onDetachedFromWindow() {
        stopFrames();
        super.onDetachedFromWindow();
    }

    @Override public void doFrame(long frameTimeNanos) {
        scheduled = false;
        if (!requested || !isAttachedToWindow()) return;
        if (previousFrame != 0) {
            double elapsed = Math.max(0, (frameTimeNanos - previousFrame) / 1e9);
            accumulator = Math.min(accumulator + elapsed, STEP * MAX_STEPS);
            int steps = 0;
            while (accumulator >= STEP && steps < MAX_STEPS) {
                scene.step((float) STEP);
                accumulator -= STEP;
                steps++;
            }
        }
        previousFrame = frameTimeNanos;
        invalidate();
        scheduleFrame();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        scene.draw(canvas, getWidth(), getHeight(), (float) (accumulator / STEP));
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                tapCandidate = requested;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(event.getX() - downX) > touchSlop
                        || Math.abs(event.getY() - downY) > touchSlop) tapCandidate = false;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                tapCandidate = false;
                return true;
            case MotionEvent.ACTION_UP:
                if (tapCandidate && requested && getWidth() > 0 && getHeight() > 0
                        && Math.abs(event.getX() - downX) <= touchSlop
                        && Math.abs(event.getY() - downY) <= touchSlop) {
                    scene.tap(event.getX(), event.getY(), getWidth(), getHeight());
                    invalidate();
                    performClick();
                }
                tapCandidate = false;
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
