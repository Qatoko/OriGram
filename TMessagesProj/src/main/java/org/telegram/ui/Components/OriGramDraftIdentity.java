package org.telegram.ui.Components;

/** Shared namespace for local draft records. Existing attachment DB keys are unchanged. */
public final class OriGramDraftIdentity {
    private OriGramDraftIdentity() {}

    static String accountPrefix(int account) {
        return account + ":";
    }

    static String userPrefix(int account, long user) {
        return accountPrefix(account) + user + ":";
    }

    public static String chatKey(int account, long user, long dialog, long thread, int mode) {
        return userPrefix(account, user) + dialog + ":" + thread + ":" + mode;
    }

    static String editKey(int account, long user, long dialog, int message) {
        return userPrefix(account, user) + dialog + ":edit:" + message;
    }
}
