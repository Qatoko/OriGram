package org.telegram.messenger;

/** A folder badge counts dialogs, not the number of unread messages or topics. */
final class OriGramFolderUnreadTransition {
    private OriGramFolderUnreadTransition() {}

    // Aggregate topic state separately from dialog totals. A forum can have unread
    // topics even if the cached parent dialog counters and flags are all zero.
    static final String TOPIC_STATE = "MAX(CASE WHEN unread_count > 0 THEN 1 ELSE 0 END) AS unread, "
            + "MAX(CASE WHEN unread_mentions > 0 THEN 1 ELSE 0 END) AS mentions";
    static final String UNREAD_DIALOGS = "SELECT d.did, d.folder_id, d.unread_count, d.unread_count_i, d.flags, "
            + "COALESCE(t.unread, 0), COALESCE(t.mentions, 0) FROM dialogs d LEFT JOIN "
            + "(SELECT did, " + TOPIC_STATE + " FROM topics WHERE unread_count > 0 OR unread_mentions > 0 GROUP BY did) t "
            + "ON t.did = d.did WHERE d.unread_count > 0 OR d.unread_count_i > 0 OR (d.flags & 1) != 0 OR t.did IS NOT NULL";

    static boolean isNewUnreadDialog(int count, boolean hadUnread, boolean hadMentions) {
        return count > 0 && !hadUnread && !hadMentions;
    }

    static boolean requiresReadReconciliation(int count, boolean hadUnread, boolean hadMentions, boolean manualMarked) {
        return count == 0 && (!hadUnread || hadMentions || manualMarked);
    }

    static boolean topicStateChanged(boolean unread, boolean mentions, boolean manualMarked,
                                     boolean indexedUnread, boolean indexedMentions) {
        return (unread || manualMarked) != indexedUnread || mentions != indexedMentions;
    }

    static boolean isUnread(int count, int mentions, int flags) {
        return count > 0 || mentions > 0 || (flags & 1) != 0;
    }
}
