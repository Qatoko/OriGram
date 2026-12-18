package org.telegram.ui.Components;

/** Pure slot accounting; never truncate old drafts to fit a new limit. */
final class OriGramDraftCapacity {
    private OriGramDraftCapacity() {}

    static boolean canReserve(boolean loaded, int detached, int opened, int reservations,
                              boolean alreadyReserved, boolean reopening, int limit) {
        if (reopening) return true;
        if (!loaded || limit <= 0) return false;
        long used = (long) detached + opened + reservations;
        return alreadyReserved ? used <= limit : used < limit;
    }
}
