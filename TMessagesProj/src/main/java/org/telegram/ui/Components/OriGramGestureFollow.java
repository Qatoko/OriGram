package org.telegram.ui.Components;

import android.view.Choreographer;

/** Visual-only, frame-rate-independent finger follower. Raw touch input stays immediate. */
public final class OriGramGestureFollow implements Choreographer.FrameCallback {
    public interface Listener { void onValue(float value); }

    private static final float RESPONSE_MS = 32f;
    private static final long NO_FRAME = Long.MIN_VALUE;
    private final Listener listener;
    private final float epsilon, responseMs;
    private float value, target;
    private long previousFrame = NO_FRAME;
    private boolean pending, dispatching;

    public OriGramGestureFollow(float initial, float epsilon, Listener listener) {
        this(initial, epsilon, RESPONSE_MS, listener);
    }

    /** Optional slower visual response for a discrete sheet-height threshold. */
    public OriGramGestureFollow(float initial, float epsilon, float responseMs, Listener listener) {
        this.value = this.target = Float.isFinite(initial) ? initial : 0f;
        this.epsilon = Float.isFinite(epsilon) ? Math.max(.00001f, epsilon) : .001f;
        this.responseMs = Float.isFinite(responseMs) ? Math.max(1f, responseMs) : RESPONSE_MS;
        this.listener = listener;
    }

    public float get() { return value; }

    public void setTarget(float next) {
        if (!Float.isFinite(next)) return;
        target = next;
        schedule();
    }

    private void schedule() {
        if (pending || dispatching || target == value) return;
        if (previousFrame == NO_FRAME) previousFrame = System.nanoTime();
        pending = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** Stop at the actual rendered value before a release animation. */
    public void stop() {
        if (pending) Choreographer.getInstance().removeFrameCallback(this);
        pending = false;
        previousFrame = NO_FRAME;
        target = value;
    }

    public void snap(float next) {
        if (!Float.isFinite(next)) return;
        stop();
        value = target = next;
        listener.onValue(value);
    }

    public static float step(float value, float target, float elapsedMs) {
        return step(value, target, elapsedMs, RESPONSE_MS);
    }

    private static float step(float value, float target, float elapsedMs, float responseMs) {
        return (float) (value + ((double) target - value)
                * -Math.expm1(-Math.max(0f, elapsedMs) / responseMs));
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!pending) return;
        pending = false;
        if (target == value) {
            previousFrame = NO_FRAME;
            return;
        }
        final long elapsedNanos = Math.max(0L, frameTimeNanos - previousFrame);
        final float elapsed = Math.min(64f, elapsedNanos / 1000000f);
        previousFrame = Math.max(previousFrame, frameTimeNanos);
        final float old = value;
        value = step(value, target, elapsed, responseMs);
        if (Math.abs((double) target - value) <= epsilon || elapsed > 0f && value == old) {
            value = target;
        }
        dispatching = true;
        try {
            if (value != old) listener.onValue(value);
        } finally {
            dispatching = false;
            if (value == target) previousFrame = NO_FRAME;
            // A listener may stop, snap or retarget this follower. Only the
            // latest target wins, and there is at most one queued callback.
            schedule();
        }
    }
}
