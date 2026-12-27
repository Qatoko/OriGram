package org.telegram.ui.Components;

import android.text.TextUtils;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import java.util.HashMap;
import java.util.function.Consumer;

/** UI-thread edit sessions; committed bytes use the existing attachment draft database/queue. */
public final class OriGramEditDrafts {
    private static final HashMap<String, Session> ACTIVE = new HashMap<>();

    private OriGramEditDrafts() {}

    public static void clear() {
        ACTIVE.clear();
        OriGramDraftDiskQueue.clearEditDrafts();
    }

    static void clearAccount(int account) {
        ACTIVE.keySet().removeIf(key -> key.startsWith(OriGramDraftIdentity.accountPrefix(account)));
        // The shared account cleanup deletes both attachment and edit rows.
    }

    static boolean isActive(String key) { return ACTIVE.containsKey(key); }

    private static String key(int account, long user, MessageObject message) {
        return OriGramDraftIdentity.editKey(account, user, message.getDialogId(), message.getId());
    }

    static void discard(int account, long user, MessageObject message) {
        if (user == 0 || message == null || message.getId() <= 0) return;
        String key = key(account, user, message);
        ACTIVE.remove(key);
        OriGramDraftDiskQueue.delete(key, message.getId());
    }

    static Session open(int account, long user, MessageObject message, EditTextCaption field) {
        if (!SharedConfig.MessageOption.COMPOSER_EDIT_DRAFTS.enabled() || user == 0) return null;
        String key = key(account, user, message);
        int id = message.getId();
        if (ChatAttachAlert.isOriGramManagementDeleting(key, id)) return null;
        OriGramComposerHistory.State original = OriGramComposerHistory.snapshot(field);
        if (original == null) return null;
        Session session = new Session(account, user, key, id, message.messageOwner.edit_date,
                message.messageOwner.message, original);
        ACTIVE.put(key, session);
        return session;
    }

    static final class Session {
        final String key, source;
        final int revision, account, id;
        final long user;
        final OriGramComposerHistory.State original;
        boolean loading = true;
        private boolean changedWhileLoading;
        private byte[] lastQueued;
        private boolean deleted;

        Session(int account, long user, String key, int id, int revision, String source,
                OriGramComposerHistory.State original) {
            this.account = account;
            this.user = user;
            this.key = key;
            this.id = id;
            this.revision = revision;
            this.source = source;
            this.original = original;
        }

        private boolean valid() {
            return ACTIVE.get(key) == this && UserConfig.getInstance(account).getClientUserId() == user;
        }

        boolean matches(MessageObject message) {
            return valid() && message != null && message.messageOwner != null
                    && key.equals(OriGramEditDrafts.key(account, user, message))
                    && message.messageOwner.edit_date == revision && TextUtils.equals(source, message.messageOwner.message);
        }

        void load(Consumer<OriGramComposerHistory.State> ready) {
            OriGramDraftDiskQueue.loadEntry(key, id, entry -> {
                if (!valid()) return;
                loading = false;
                if (changedWhileLoading || !SharedConfig.MessageOption.COMPOSER_EDIT_DRAFTS.enabled()) return;
                if (entry == null) return;
                try {
                    if (entry.header.kind != OriGramDraftDiskQueue.EDIT
                            || entry.header.codecVersion != OriGramEditDraftCodec.VERSION || entry.assetGeneration != null) return;
                    byte[] payload = entry.copyPayload();
                    OriGramEditDraftCodec.Snapshot saved = OriGramEditDraftCodec.decode(payload);
                    if (saved.revision != revision || !TextUtils.equals(saved.source, source)
                            || !original.same(saved.original)) {
                        // Server changed since this edit started; never overwrite it.
                        erase();
                        return;
                    }
                    lastQueued = payload;
                    ready.accept(saved.edited);
                } catch (RuntimeException error) {
                    FileLog.e(error);
                }
            });
        }

        void remember(MessageObject message, EditTextCaption field) {
            if (!valid() || !SharedConfig.MessageOption.COMPOSER_EDIT_DRAFTS.enabled()) return;
            if (!matches(message)) { erase(); return; }
            OriGramComposerHistory.State edited = field == null ? null : OriGramComposerHistory.snapshot(field);
            if (edited == null) return; // do not destroy a previous valid snapshot on unsupported formatting
            if (original.same(edited)) {
                if (!loading || changedWhileLoading) erase();
                return;
            }
            // Reads and writes share the serial queue. A new edit can be committed
            // while its old record is still being loaded, even if the host closes.
            if (loading) changedWhileLoading = true;
            try {
                byte[] payload = OriGramEditDraftCodec.encode(new OriGramEditDraftCodec.Snapshot(revision, source, original, edited));
                if (java.util.Arrays.equals(lastQueued, payload)) return;
                lastQueued = payload;
                deleted = false;
                OriGramAttachmentDraftStore.Header header = new OriGramAttachmentDraftStore.Header(
                        id, OriGramDraftDiskQueue.EDIT, 1, OriGramEditDraftCodec.VERSION, null);
                OriGramDraftDiskQueue.put(key, new OriGramAttachmentDraftStore.Entry(header, payload), 0, success -> {
                    if (!success && lastQueued == payload) lastQueued = null;
                });
            } catch (RuntimeException error) { FileLog.e(error); }
        }

        private void erase() {
            if (!valid() || deleted) return;
            lastQueued = null;
            deleted = true;
            OriGramDraftDiskQueue.delete(key, id);
        }

        void close() {
            if (ACTIVE.get(key) == this) ACTIVE.remove(key);
        }

        void discard() {
            erase();
            close();
        }
    }
}
