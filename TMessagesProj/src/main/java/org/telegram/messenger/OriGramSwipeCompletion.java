package org.telegram.messenger;

/** Hysteresis for raw swipe confirmation, independent of animation and display refresh. */
public final class OriGramSwipeCompletion {
    private boolean complete;

    /** Returns true exactly once on each entry, after a deliberate reversal has re-armed it. */
    public boolean update(float distance, float threshold, float reverseSlop) {
        if (complete) {
            if (distance <= threshold - reverseSlop) complete = false;
            return false;
        }
        if (distance >= threshold) {
            complete = true;
            return true;
        }
        return false;
    }

    public boolean isComplete() { return complete; }
    public void reset() { complete = false; }
}
