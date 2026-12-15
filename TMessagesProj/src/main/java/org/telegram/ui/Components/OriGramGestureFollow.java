package org.telegram.ui.Components;

import android.view.Choreographer;

/** Visual-only, frame-rate-independent finger follower. Raw touch input stays immediate. */
public final class OriGramGestureFollow implements Choreographer.FrameCallback {
    public interface Listener { void onValue(float value); }

    private static final float RESPONSE_MS = 32f;
    private final Listener listener;
    private final float epsilon;
    private float value, target;
    private long previousFrame;
    private boolean scheduled;

    public OriGramGestureFollow(float initial, float epsilon, Listener listener) {
        this.value = this.target = initial;
        this.epsilon = Math.max(.00001f, epsilon);
        this.listener = listener;
    }

    public float get() { return value; }

    public void setTarget(float next) {
        if (!Float.isFinite(next)) return;
        target = next;
        if (!scheduled && target != value) {
            scheduled = true;
            previousFrame = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    /** Stop at the actual rendered value before a release animation. */
    public void stop() {
        if (scheduled) Choreographer.getInstance().removeFrameCallback(this);
        scheduled = false;
        previousFrame = 0;
        target = value;
    }

    public void snap(float next) {
        stop();
        value = target = next;
        listener.onValue(value);
    }

    public static float step(float value, float target, float elapsedMs) {
        return value + (target - value) * (float) -Math.expm1(-Math.max(0f, elapsedMs) / RESPONSE_MS);
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!scheduled) return;
        final float elapsed = previousFrame == 0 ? 8.33f : Math.min(64f, Math.max(0f, (frameTimeNanos - previousFrame) / 1000000f));
        previousFrame = frameTimeNanos;
        value = step(value, target, elapsed);
        if (Math.abs(target - value) <= epsilon) {
            value = target;
            scheduled = false;
            previousFrame = 0;
        }
        listener.onValue(value);
        if (scheduled) Choreographer.getInstance().postFrameCallback(this);
    }
}
