package org.telegram.messenger;

import java.util.ArrayList;
import java.util.function.ToIntFunction;
import java.util.function.Predicate;

/** Stable presentation-only partition. Does not mutate controller lists. */
public final class OriGramUnreadOrder {
    public static final int STANDARD = 0, BELOW_PINNED = 1, ABOVE_PINNED = 2, REVERSED = 3;

    private OriGramUnreadOrder() {}

    public static int normalize(int mode) {
        return mode == BELOW_PINNED || mode == ABOVE_PINNED || mode == REVERSED ? mode : STANDARD;
    }

    public static int rank(int mode, boolean special, boolean pinned, boolean unread) {
        if (special) return 0;
        if (pinned) return mode == ABOVE_PINNED ? 2 : 1;
        if (unread) return mode == ABOVE_PINNED ? 1 : 2;
        return 3;
    }

    /** Independent date direction and unread placement. Keep special rows in
     * their original slots when reversing; ordinary groups remain stable. */
    public static <T> ArrayList<T> arrange(ArrayList<T> source, int priority, boolean reverse,
            Predicate<T> fixed, Predicate<T> pinned, Predicate<T> unread) {
        if (!reverse) return partition(source, priority,
                item -> rank(priority, fixed.test(item), pinned.test(item), unread.test(item)));
        ArrayList<T> reversed = OriGramReverseDialogOrder.reverse(source, fixed);
        if (priority != ABOVE_PINNED && priority != BELOW_PINNED) return reversed;
        ArrayList<T> ordinary = new ArrayList<>();
        for (T item : reversed) if (!fixed.test(item)) ordinary.add(item);
        // In reversed lists the recent/pinned end is at the bottom, but
        // above/below still describes the actual visible side of the pins.
        ArrayList<T> ordered = partition(ordinary, priority, item -> {
            if (pinned.test(item)) return priority == ABOVE_PINNED ? 3 : 2;
            if (unread.test(item)) return priority == ABOVE_PINNED ? 2 : 3;
            return 1;
        });
        if (ordered == ordinary) return reversed;
        ArrayList<T> result = new ArrayList<>(reversed);
        int next = 0;
        for (int i = 0; i < result.size(); i++) {
            if (!fixed.test(reversed.get(i))) result.set(i, ordered.get(next++));
        }
        return result;
    }

    public static <T> ArrayList<T> partition(ArrayList<T> source, int mode, ToIntFunction<T> rank) {
        if (mode != BELOW_PINNED && mode != ABOVE_PINNED || source.size() < 2) return source;
        int n = source.size();
        byte[] ranks = new byte[n];
        int[] counts = new int[4];
        int last = 0;
        boolean ordered = true;
        for (int i = 0; i < n; i++) {
            int value = rank.applyAsInt(source.get(i));
            ranks[i] = (byte) value;
            counts[value]++;
            if (value < last) ordered = false;
            last = value;
        }
        if (ordered) return source;
        int[] next = {0, counts[0], counts[0] + counts[1], counts[0] + counts[1] + counts[2]};
        ArrayList<T> result = new ArrayList<>(source);
        for (int i = 0; i < n; i++) result.set(next[ranks[i]]++, source.get(i));
        return result;
    }
}
