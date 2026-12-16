package org.telegram.messenger;

import java.util.HashMap;
import java.util.List;

/** Storage-queue-only index of unread dialogs whose notifications are enabled.
 * Aggregate category counts plus explicit-peer adjustments avoid scanning the
 * entire dialog list for every filter or UI frame. Secret chats retain their
 * own mute state while sharing a peer's inclusion/exclusion rules. */
final class OriGramFolderUnreadIndex {
    private static final int CATEGORIES = 5;
    private static final int EXCLUDE_ARCHIVED = 0x80, ONLY_ARCHIVED = 0x100;
    private final int[] totals = new int[CATEGORIES * 2];
    private final HashMap<Long, int[]> peers = new HashMap<>();
    private final HashMap<Long, Entry> dialogs = new HashMap<>();

    private static final class Entry {
        final long peer;
        final int slot;
        Entry(long peer, int slot) { this.peer = peer; this.slot = slot; }
    }

    void clear() {
        java.util.Arrays.fill(totals, 0);
        peers.clear();
        dialogs.clear();
    }

    void remove(long dialog) {
        Entry old = dialogs.remove(dialog);
        if (old == null) return;
        totals[old.slot]--;
        int[] counts = peers.get(old.peer);
        counts[old.slot]--;
        boolean empty = true;
        for (int count : counts) if (count != 0) { empty = false; break; }
        if (empty) peers.remove(old.peer);
    }

    void put(long dialog, long peer, int category, boolean archived) {
        remove(dialog);
        int categoryIndex = Integer.numberOfTrailingZeros(category);
        if (categoryIndex < 0 || categoryIndex >= CATEGORIES) return;
        int slot = categoryIndex + (archived ? CATEGORIES : 0);
        dialogs.put(dialog, new Entry(peer, slot));
        totals[slot]++;
        int[] counts = peers.get(peer);
        if (counts == null) {
            counts = new int[CATEGORIES * 2];
            peers.put(peer, counts);
        }
        counts[slot]++;
    }

    private int matching(int[] counts, int flags) {
        int sum = 0;
        for (int i = 0; i < counts.length; i++) {
            boolean archived = i >= CATEGORIES;
            if (archived && (flags & EXCLUDE_ARCHIVED) != 0
                    || !archived && (flags & ONLY_ARCHIVED) != 0) continue;
            if ((flags & (1 << (i % CATEGORIES))) != 0) sum += counts[i];
        }
        return sum;
    }

    int count(int flags, List<Long> always, List<Long> never) {
        int sum = matching(totals, flags);
        if (always != null) {
            for (Long peer : new java.util.HashSet<>(always)) {
                if (never != null && never.contains(peer)) continue;
                int[] counts = peers.get(peer);
                if (counts != null) {
                    int all = 0;
                    for (int n : counts) all += n;
                    sum += all - matching(counts, flags);
                }
            }
        }
        if (never != null) {
            for (Long peer : new java.util.HashSet<>(never)) {
                int[] counts = peers.get(peer);
                if (counts != null) sum -= matching(counts, flags);
            }
        }
        return Math.max(0, sum);
    }
}
