package org.telegram.messenger;

import java.util.ArrayList;
import java.util.function.Predicate;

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
}
