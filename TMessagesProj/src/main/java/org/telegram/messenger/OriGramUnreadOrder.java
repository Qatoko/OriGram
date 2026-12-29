package org.telegram.messenger;

import java.util.ArrayList;
import java.util.function.ToIntFunction;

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
