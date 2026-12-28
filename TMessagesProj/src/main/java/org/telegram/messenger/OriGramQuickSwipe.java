package org.telegram.messenger;

import java.util.List;
import java.util.function.Predicate;

/** Header-only gesture recognition and ordered neighbor selection. */
public final class OriGramQuickSwipe {
    private OriGramQuickSwipe() {}

    public static final int WAIT = 0, REJECT = 2, DOWN = 3;
    public static final int PREVIOUS = -1, NEXT = 1;

    /** A leftward motion advances; vertical/late motions stay with the native view. */
    public static int classify(float dx, float dy, float slop, long elapsed, long longPressTimeout) {
        float x = Math.abs(dx), y = Math.abs(dy);
        if (elapsed >= longPressTimeout || y > slop && y >= x) return REJECT;
        if (x >= slop && x >= 1.8f * y) return dx < 0 ? NEXT : PREVIOUS;
        return WAIT;
    }

    /** Keep disabled directions with the native header; never reinterpret them as another action. */
    public static int classifyHeader(float dx, float dy, float slop, long elapsed, long longPressTimeout,
                                     boolean horizontalEnabled, boolean downEnabled) {
        if (!horizontalEnabled && !downEnabled) return REJECT;
        if (elapsed < longPressTimeout && dy >= slop && dy >= 1.8f * Math.abs(dx)) {
            return downEnabled ? DOWN : REJECT;
        }
        int direction = classify(dx, dy, slop, elapsed, longPressTimeout);
        if (!horizontalEnabled && (direction == NEXT || direction == PREVIOUS)) return REJECT;
        return direction;
    }

    public static boolean shouldCommit(int direction, float dx, float dy, float minimum) {
        return (direction == NEXT && dx <= -minimum || direction == PREVIOUS && dx >= minimum)
                && Math.abs(dx) >= 1.8f * Math.abs(dy);
    }

    public static <T> T neighbor(List<T> ordered, Predicate<T> current, Predicate<T> eligible, int direction) {
        if (ordered == null || direction != NEXT && direction != PREVIOUS) return null;
        int n = ordered.size();
        for (int i = 0; i < n; i++) {
            if (!current.test(ordered.get(i))) continue;
            for (int j = i + direction; j >= 0 && j < n; j += direction) {
                T value = ordered.get(j);
                if (eligible.test(value)) return value;
            }
            return null;
        }
        return null;
    }
}
