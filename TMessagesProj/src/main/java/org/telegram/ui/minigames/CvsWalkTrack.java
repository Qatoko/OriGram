package org.telegram.ui.minigames;

/** Repeatable demonstration: accelerate, walk, stop, attack, walk and collapse.
 * Position is the integral of the speed ramps, so pose and motion agree. */
final class CvsWalkTrack {
    static final float DURATION = 10f;
    static final float TRAVEL = 8.0f;
    private static final float MOVING_SECONDS = 7.2f;

    private CvsWalkTrack() {}

    static float phase(float time) {
        float p = time % DURATION;
        return p < 0 ? p + DURATION : p;
    }

    static float speed(float t) {
        if (t <= 0f || t >= 10f) return 0f;
        if (t < .3f) return t / .3f;
        if (t < 4.2f) return 1f;
        if (t < 4.5f) return (4.5f - t) / .3f;
        if (t < 5.2f) return 0f;
        if (t < 5.5f) return (t - 5.2f) / .3f;
        if (t < 8.2f) return 1f;
        if (t < 8.5f) return (8.5f - t) / .3f;
        return 0f;
    }

    private static float ramp(float t, float start, boolean rising) {
        float x = Math.max(0f, Math.min(.3f, t - start));
        return rising ? x * x / .6f : x - x * x / .6f;
    }

    private static float flat(float t, float start, float end) {
        return Math.max(0f, Math.min(end - start, t - start));
    }

    static float distance(float t) {
        float area = ramp(t, 0f, true) + flat(t, .3f, 4.2f)
                + ramp(t, 4.2f, false) + ramp(t, 5.2f, true)
                + flat(t, 5.5f, 8.2f) + ramp(t, 8.2f, false);
        return TRAVEL * CvsSkeleton.clamp01(area / MOVING_SECONDS);
    }

    static float opacity(float t) {
        return CvsSkeleton.ease(Math.min(t, DURATION - t) / .25f);
    }
}
