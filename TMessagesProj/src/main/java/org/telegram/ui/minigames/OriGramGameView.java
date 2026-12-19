package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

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

    OriGramGameView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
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
        accumulator = 0;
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
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            if (requested && getWidth() > 0 && getHeight() > 0) {
                scene.tap(event.getX(), event.getY(), getWidth(), getHeight());
                invalidate();
            }
            performClick();
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    /** Temporary visual probe: motion, frame pacing, touch coordinates and pause. */
    static final class TestScene implements Scene {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float time;
        private float tapX = -1;
        private float tapY = -1;

        @Override public void step(float seconds) {
            time = (time + seconds) % 4f;
        }

        @Override public void draw(Canvas canvas, int width, int height, float interpolation) {
            canvas.drawColor(0xff202b2e);
            paint.setColor(0xff35454a);
            for (int row = 1; row < 5; row++) {
                float y = height * row / 5f;
                canvas.drawLine(0, y, width, y, paint);
            }
            float phase = (time + interpolation / 60f) % 4f;
            float radius = Math.max(1, Math.min(width, height) * 0.06f);
            float x = radius + (width - 2 * radius) * (1f - Math.abs(phase - 2f) / 2f);
            paint.setColor(0xff73cbb0);
            canvas.drawCircle(x, height / 2f, radius, paint);
            if (tapX >= 0) {
                paint.setColor(0xffffd36d);
                canvas.drawCircle(tapX * width, tapY * height, radius * 0.4f, paint);
            }
        }

        @Override public void tap(float x, float y, int width, int height) {
            tapX = Math.max(0, Math.min(1, x / width));
            tapY = Math.max(0, Math.min(1, y / height));
        }
    }
}
