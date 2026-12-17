package org.telegram.ui.Components;

import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Settings inventory. No media payload crosses into settings.
 * Logical bytes exclude SQLite overhead, filesystem allocation and originals.
 * Disk totals are a committed snapshot; live entries carry independent status.
 */
public final class OriGramDraftInventory {
    public static final int POLL = OriGramDraftDiskQueue.TEXT_POLL;
    public static final int TODO = OriGramDraftDiskQueue.TEXT_TODO;
    public static final int CONTACTS = OriGramDraftDiskQueue.CONTACTS;
    public static final int GALLERY = OriGramDraftDiskQueue.GALLERY;

    public enum State { SAVED, MEMORY, SAVING, EDITING, BUSY }

    public static final class Item {
        public final String chatKey, title;
        public final long id, payloadBytes, assetBytes;
        public final int kind, count, codecVersion;
        public final State state;
        public final boolean persisted;

        Item(String chatKey, long id, int kind, int count, int codecVersion, String title,
             long payloadBytes, long assetBytes) {
            this(chatKey, id, kind, count, codecVersion, title, payloadBytes, assetBytes, State.SAVED, true);
        }

        Item(String chatKey, long id, int kind, int count, int codecVersion, String title,
             long payloadBytes, long assetBytes, State state, boolean persisted) {
            this.state = state;
            this.persisted = persisted;
            this.chatKey = chatKey;
            this.id = id;
            this.kind = kind;
            this.count = count;
            this.codecVersion = codecVersion;
            this.title = title;
            this.payloadBytes = payloadBytes;
            this.assetBytes = assetBytes;
        }

        public boolean canDelete() {
            return persisted && state == State.SAVED;
        }
    }

    public static final class Snapshot {
        public final List<Item> items;
        public final long payloadBytes, assetBytes, deviceWorkingBytes;
        public final boolean assetBytesComplete;
        public final int savedCount;

        Snapshot(List<Item> items, long payloadBytes, long assetBytes,
                 boolean assetBytesComplete, long deviceWorkingBytes) {
            this(items, payloadBytes, assetBytes, assetBytesComplete, deviceWorkingBytes, items.size());
        }

        Snapshot(List<Item> items, long payloadBytes, long assetBytes,
                 boolean assetBytesComplete, long deviceWorkingBytes, int savedCount) {
            this.savedCount = savedCount;
            this.items = Collections.unmodifiableList(new ArrayList<>(items));
            this.payloadBytes = payloadBytes;
            this.assetBytes = assetBytes;
            this.assetBytesComplete = assetBytesComplete;
            this.deviceWorkingBytes = deviceWorkingBytes;
        }
    }

    public static final class DeletionResult {
        public final int removed, skipped;
        public final boolean success;

        DeletionResult(int removed, int skipped, boolean success) {
            this.removed = removed;
            this.skipped = skipped;
            this.success = success;
        }
    }

    private OriGramDraftInventory() {}

    /** Only selected committed records belonging to the current authorization. */
    public static void delete(int account, List<Item> items, Consumer<DeletionResult> callback) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            callback.accept(new DeletionResult(0, items.size(), false));
            return;
        }
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId <= 0L) {
            callback.accept(new DeletionResult(0, items.size(), false));
            return;
        }
        ChatAttachAlert.deleteOriGramInventory(account, userId, items, callback);
    }

    /** Call on UI thread. Null means unavailable, never an empty inventory. */
    public static void load(int account, Consumer<Snapshot> callback) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            callback.accept(null);
            return;
        }
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId <= 0L) {
            callback.accept(null);
            return;
        }
        OriGramDraftDiskQueue.loadInventory(account, userId, snapshot -> {
            // An account slot can be reused while disk work is pending.
            callback.accept(UserConfig.getInstance(account).getClientUserId() == userId && snapshot != null
                    ? ChatAttachAlert.mergeOriGramLiveInventory(account, userId, snapshot) : null);
        });
    }
}
