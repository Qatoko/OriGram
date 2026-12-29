package org.telegram.messenger;

/** A folder badge counts dialogs, not the number of unread messages or topics. */
final class OriGramFolderUnreadTransition {
    private OriGramFolderUnreadTransition() {}

    static boolean isNewUnreadDialog(int count, boolean hadUnread, boolean hadMentions) {
        return count > 0 && !hadUnread && !hadMentions;
    }

    static boolean isUnread(int count, int mentions, int flags) {
        return count > 0 || mentions > 0 || (flags & 1) != 0;
    }
}
