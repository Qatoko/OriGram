package org.telegram.messenger;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;

/** Queue-thread ordering only. FileLoaderPriorityQueue owns the actual transfers and timers. */
final class DownloadQueueOrder<T> {
    static final int MAX_ACTIVE = 2;
    static final int HIGH_PRIORITY = 1 << 20;
    private static final long PREEMPT_INTERVAL_MS = 10_000L;
    private static final long FAIR_WAIT_MS = 120_000L;
    private static final long FINISH_BYTES = 32L * 1024 * 1024;

    /** Small files use strict priority. Preserve FIFO ties when a viewer changes priority in place. */
    static <T> void insertByPriority(List<T> queue, T item, ToIntFunction<T> priority) {
        int value = priority.applyAsInt(item);
        int index = queue.indexOf(item);
        if (index >= 0) {
            if ((index == 0 || priority.applyAsInt(queue.get(index - 1)) >= value)
                    && (index + 1 == queue.size() || priority.applyAsInt(queue.get(index + 1)) <= value)) {
                return;
            }
            queue.remove(index);
        }
        int low = 0, high = queue.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (priority.applyAsInt(queue.get(middle)) < value) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        queue.add(low, item);
    }

    // One record per large transfer. Never reference the key here: a remove/add
    // priority refresh must retain its age, but a completed transfer must be collectible.
    private static final class State {
        final long arrival;
        long waitingSince = -1;
        boolean active, protectedFromPreemption;

        // Snapshot once per pass so the comparator never observes changing progress.
        int priority, band;
        boolean ordinary, preFinished, aged;
        long remaining;

        State(long arrival) {
            this.arrival = arrival;
        }
    }

    private final WeakHashMap<T, State> states = new WeakHashMap<>();
    private final Comparator<T> comparator = (a, b) -> compare(states.get(a), states.get(b));
    private final int[] slots = new int[MAX_ACTIVE];
    private long nextArrival;
    private long lastPreemption = -PREEMPT_INTERVAL_MS;

    void register(T item) {
        if (!states.containsKey(item)) {
            states.put(item, new State(++nextArrival));
        }
    }

    void cancel(T item) {
        states.remove(item);
    }

    void releasePlayback(T item) {
        states.get(item).active = false;
    }

    void snapshot(T item, int priority, boolean ordinary, boolean preFinished, long remaining, long now) {
        State state = states.get(item);
        state.priority = priority;
        state.band = priority == Integer.MAX_VALUE ? 3 : priority >= HIGH_PRIORITY ? 2 : priority > 0 ? 1 : 0;
        state.ordinary = ordinary;
        state.preFinished = preFinished;
        state.remaining = remaining;
        if (!state.active && state.waitingSince < 0) {
            state.waitingSince = now;
        }
        state.aged = !state.active && now - state.waitingSince >= FAIR_WAIT_MS;
    }

    void setActive(T item, boolean active, long now) {
        State state = states.get(item);
        if (active) {
            if (state.ordinary && state.aged) {
                state.protectedFromPreemption = true;
            }
            state.waitingSince = -1;
        } else if (state.active) {
            state.waitingSince = now;
        }
        state.active = active;
    }

    private static int compare(State a, State b) {
        if (a.band != b.band) return Integer.compare(b.band, a.band);
        if (a.ordinary != b.ordinary) return a.ordinary ? 1 : -1;
        if (!a.ordinary) return Integer.compare(b.priority, a.priority);
        if (a.active != b.active) return a.active ? -1 : 1;
        if (!a.active) {
            if (a.aged != b.aged) return a.aged ? -1 : 1;
            int order = a.aged ? Long.compare(a.waitingSince, b.waitingSince)
                    : Long.compare(a.remaining, b.remaining);
            if (order != 0) return order;
        }
        return Long.compare(a.arrival, b.arrival);
    }

    void sort(List<T> queue) {
        queue.sort(comparator);
    }

    /** At most one swap per interval. Return the delay for a second eligible
     * candidate, or zero when no timer is needed. The timer takes a fresh snapshot. */
    long preempt(List<T> queue, int max, long now) {
        max = Math.min(max, slots.length);
        if (max <= 0 || queue.size() <= max) return 0;
        int count = 0;
        for (int i = 0; i < queue.size(); i++) {
            State candidate = states.get(queue.get(i));
            if (candidate.preFinished) continue;
            if (count < max) {
                slots[count++] = i;
                continue;
            }
            if (!candidate.ordinary || candidate.active || candidate.remaining <= 0) continue;
            int victim = -1;
            long largest = FINISH_BYTES;
            for (int j = 0; j < count; j++) {
                State running = states.get(queue.get(slots[j]));
                if (!running.active || !running.ordinary || running.protectedFromPreemption
                        || running.band != candidate.band || running.remaining <= largest) continue;
                // Only interrupt an ordinary transfer for at least 30% less work.
                if (candidate.remaining > running.remaining / 10 * 7 + running.remaining % 10 * 7 / 10) continue;
                victim = slots[j];
                largest = running.remaining;
            }
            if (victim < 0) continue;
            long cooldown = PREEMPT_INTERVAL_MS - (now - lastPreemption);
            if (cooldown > 0) return cooldown;
            Collections.swap(queue, victim, i);
            lastPreemption = now;
            // Keep scanning for another eligible slot. The just-promoted item
            // was not active in this snapshot, so it cannot be displaced.
        }
        return 0;
    }
}
