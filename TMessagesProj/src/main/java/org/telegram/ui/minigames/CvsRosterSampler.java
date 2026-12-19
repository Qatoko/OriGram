package org.telegram.ui.minigames;

import java.util.ArrayList;
import java.util.Random;

/** Bounded uniform sample, independent of the total number of loaded dialogs. */
final class CvsRosterSampler<T> {
    private final int limit;
    private final Random random;
    private final ArrayList<T> items;
    private int seen;

    CvsRosterSampler(int limit, Random random) {
        if (limit <= 0) throw new IllegalArgumentException("limit");
        this.limit = limit;
        this.random = random;
        items = new ArrayList<>(limit);
    }

    void offer(T item) {
        seen++;
        if (items.size() < limit) {
            items.add(item);
        } else {
            int index = random.nextInt(seen);
            if (index < limit) items.set(index, item);
        }
    }

    ArrayList<T> items() { return new ArrayList<>(items); }
}
