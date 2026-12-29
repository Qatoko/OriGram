package org.telegram.messenger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Presentation-only order; special rows keep their native positions. */
public final class OriGramReverseDialogOrder {
    private OriGramReverseDialogOrder() {}

    public static <T> ArrayList<T> reverse(ArrayList<T> source, Predicate<T> fixed) {
        ArrayList<T> result = source;
        int left = 0, right = source.size() - 1;
        while (left < right) {
            while (left < right && fixed.test(source.get(left))) left++;
            while (left < right && fixed.test(source.get(right))) right--;
            if (left >= right) break;
            if (result == source) result = new ArrayList<>(source);
            result.set(left, source.get(right));
            result.set(right, source.get(left));
            left++;
            right--;
        }
        return result;
    }

    /** Test the oldest real dialogs in controller order, regardless of their displayed indices. */
    public static <T> boolean isNearOldest(List<T> nativeOrder, int window,
            Predicate<T> fixed, Predicate<T> visible) {
        int remaining = window;
        for (int i = nativeOrder.size() - 1; i >= 0 && remaining > 0; i--) {
            T item = nativeOrder.get(i);
            if (fixed.test(item)) continue;
            if (visible.test(item)) return true;
            remaining--;
        }
        return false;
    }

    /** Locate the newest available native entry by identity, not by visual position. */
    public static <T> int newestPosition(List<T> nativeOrder, Predicate<T> fixed,
            ToIntFunction<T> displayPosition) {
        for (T item : nativeOrder) {
            if (fixed.test(item)) continue;
            int position = displayPosition.applyAsInt(item);
            if (position >= 0) return position;
        }
        return -1;
    }
}
