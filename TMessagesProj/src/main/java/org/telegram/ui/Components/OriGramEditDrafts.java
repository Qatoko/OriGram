package org.telegram.ui.Components;

import android.text.TextUtils;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SharedConfig;
import java.util.LinkedHashMap;
import java.util.Map;

/** UI-thread, memory-only cache; contains detached composer snapshots, never a View or MessageObject. */
public final class OriGramEditDrafts {
    private static final int MAX_DRAFTS = 16;
    private static long generation;
    private static final java.util.HashMap<Integer, Long> accountGenerations = new java.util.HashMap<>();
    private static final LinkedHashMap<String, Entry> CACHE = new LinkedHashMap<String, Entry>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > MAX_DRAFTS;
        }
    };

    private OriGramEditDrafts() {}

    public static void clear() {
        CACHE.clear();
        generation++;
    }

    static void clearAccount(int account) {
        CACHE.keySet().removeIf(key -> key.startsWith(OriGramDraftIdentity.accountPrefix(account)));
        accountGenerations.put(account, accountGenerations.getOrDefault(account, 0L) + 1);
    }

    private static final class Entry {
        final int revision;
        final OriGramComposerHistory.State original, edited;
        Entry(int revision, OriGramComposerHistory.State original, OriGramComposerHistory.State edited) {
            this.revision = revision;
            this.original = original;
            this.edited = edited;
        }
    }

    private static String key(int account, long user, MessageObject message) {
        return OriGramDraftIdentity.editKey(account, user, message.getDialogId(), message.getId());
    }

    static void discard(int account, long user, MessageObject message) {
        if (user != 0 && message != null) CACHE.remove(key(account, user, message));
    }

    static Session open(int account, long user, MessageObject message, EditTextCaption field) {
        if (!SharedConfig.MessageOption.COMPOSER_EDIT_DRAFTS.enabled() || user == 0) return null;
        String key = key(account, user, message);
        OriGramComposerHistory.State original = OriGramComposerHistory.snapshot(field);
        if (original == null) {
            CACHE.remove(key);
            return null;
        }
        int revision = message.messageOwner.edit_date;
        Entry saved = CACHE.get(key);
        if (saved != null && (saved.revision != revision || !original.same(saved.original))) {
            CACHE.remove(key);
            saved = null;
        }
        return new Session(account, key, revision, message.messageOwner.message, original, saved == null ? null : saved.edited);
    }

    static final class Session {
        final String key, source;
        final int revision, account;
        final long epoch = generation, accountEpoch;
        final OriGramComposerHistory.State original;
        final OriGramComposerHistory.State restored;

        Session(int account, String key, int revision, String source, OriGramComposerHistory.State original,
                OriGramComposerHistory.State restored) {
            this.account = account;
            this.accountEpoch = accountGenerations.getOrDefault(account, 0L);
            this.key = key;
            this.revision = revision;
            this.source = source;
            this.original = original;
            this.restored = restored;
        }

        private boolean valid() {
            return epoch == generation && accountEpoch == accountGenerations.getOrDefault(account, 0L);
        }

        void remember(MessageObject message, EditTextCaption field) {
            if (!valid() || !SharedConfig.MessageOption.COMPOSER_EDIT_DRAFTS.enabled()) return;
            if (message == null || message.messageOwner == null || field == null
                    || message.messageOwner.edit_date != revision || !TextUtils.equals(source, message.messageOwner.message)) {
                discard();
                return;
            }
            OriGramComposerHistory.State edited = OriGramComposerHistory.snapshot(field);
            if (edited == null || original.same(edited)) {
                discard();
                return;
            }
            CACHE.put(key, new Entry(revision, original, edited));
        }

        void discard() {
            if (valid()) CACHE.remove(key);
        }
    }
}
