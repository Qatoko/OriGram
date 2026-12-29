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
    public static final int DOCUMENTS = OriGramDraftDiskQueue.DOCUMENTS;
    public static final int MUSIC = OriGramDraftDiskQueue.MUSIC;
    public static final int LOCATION = OriGramDraftDiskQueue.LOCATION;
    public static final int EDIT = OriGramDraftDiskQueue.EDIT;

    // Presentation-only values: never pass these to the local draft queue.
    public static final int NATIVE_TEXT = 1001, NATIVE_VOICE = 1002;

    public enum State { SAVED, MEMORY, SAVING, EDITING, BUSY, NATIVE }

    public static final class Item {
        public final String chatKey, title;
        final String revision;
        public final long id, payloadBytes, assetBytes;
        public final int kind, count, codecVersion;
        public final State state;
        public final boolean persisted;

        Item(String chatKey, long id, int kind, int count, int codecVersion, String title,
             long payloadBytes, long assetBytes, String revision) {
            this(chatKey, id, kind, count, codecVersion, title, payloadBytes, assetBytes, State.SAVED, true, revision);
        }

        Item(String chatKey, long id, int kind, int count, int codecVersion, String title,
             long payloadBytes, long assetBytes, State state, boolean persisted, String revision) {
            this.revision = revision;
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

        public boolean isNative() {
            return kind == NATIVE_TEXT || kind == NATIVE_VOICE;
        }

        public boolean canPreview() {
            return isNative() ? revision != null : persisted && state == State.SAVED;
        }

        public boolean canDelete() {
            return !isNative() && persisted && state == State.SAVED && revision != null;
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

    public static final class PreviewLine {
        public final String text, thumbnail;
        public final boolean video, spoiler;
        public final int attachments;

        PreviewLine(CharSequence text, String thumbnail, boolean video, boolean spoiler, int attachments) {
            this.text = OriGramDraftPresentation.safePreview(text);
            this.thumbnail = thumbnail;
            this.video = video;
            this.spoiler = spoiler;
            this.attachments = attachments;
        }
    }

    public static final class Preview {
        public final List<PreviewLine> lines;
        public final int omitted;
        public final boolean sourcesUnavailable;

        Preview(List<PreviewLine> lines, int omitted, boolean sourcesUnavailable) {
            this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
            this.omitted = omitted;
            this.sourcesUnavailable = sourcesUnavailable;
        }
    }

    public static final class WorkingReport {
        public final boolean referencesAvailable;
        public final long referencedBytes, unverifiedBytes, unclaimedBytes;
        public final int referencedCount, unverifiedCount, unclaimedCount;

        WorkingReport(boolean referencesAvailable, long referencedBytes, int referencedCount,
                      long unverifiedBytes, int unverifiedCount, long unclaimedBytes, int unclaimedCount) {
            this.referencesAvailable = referencesAvailable;
            this.referencedBytes = referencedBytes;
            this.referencedCount = referencedCount;
            this.unverifiedBytes = unverifiedBytes;
            this.unverifiedCount = unverifiedCount;
            this.unclaimedBytes = unclaimedBytes;
            this.unclaimedCount = unclaimedCount;
        }
    }

    private OriGramDraftInventory() {}

    /** Device-wide, on demand, read-only; null means filesystem scan failed. */
    public static void inspectWorkingCopies(Consumer<WorkingReport> callback) {
        OriGramDraftDiskQueue.inspectWorkingCopies(callback);
    }

    /** Read one immutable saved payload; never restore a picker or make a working copy. */
    public static void loadPreview(int account, Item item, Consumer<Preview> callback) {
        if (account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT && item != null && item.isNative()) {
            callback.accept(OriGramNativeDraftInventory.preview(account, item));
            return;
        }
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || item == null
                || !item.persisted || item.state != State.SAVED) {
            callback.accept(null);
            return;
        }
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId <= 0L || !item.chatKey.startsWith(account + ":" + userId + ":")) {
            callback.accept(null);
            return;
        }
        ChatAttachAlert.loadOriGramInventoryPreview(account, userId, item, callback);
    }

    /** Resolve a current native row without modifying or taking ownership of it. */
    public static long[] nativeTarget(int account, Item item) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return null;
        return OriGramNativeDraftInventory.target(account, item);
    }

    /** Navigation only: local ordinary attachment keys retain the actual topic and mode.
     * Edit keys lack the topic; legacy voice and special modes are not guessed. */
    public static long[] sourceTarget(int account, Item item) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || item == null) return null;
        if (item.isNative()) return nativeTarget(account, item);
        if (item.kind == EDIT) return null;
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user <= 0 || item.chatKey == null) return null;
        String prefix = OriGramDraftIdentity.userPrefix(account, user);
        if (!item.chatKey.startsWith(prefix)) return null;
        String[] parts = item.chatKey.substring(prefix.length()).split(":", -1);
        if (parts.length != 3 || !"0".equals(parts[2])) return null;
        try {
            long did = Long.parseLong(parts[0]), topic = Long.parseLong(parts[1]);
            if (did == Long.MIN_VALUE || topic < 0 || topic > Integer.MAX_VALUE
                    || !(org.telegram.messenger.DialogObject.isUserDialog(did)
                    || org.telegram.messenger.DialogObject.isChatDialog(did))
                    || (did > 0 && topic != 0)) return null;
            return new long[]{did, topic};
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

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

    /** Replace only the native projection, keeping the previous committed disk inventory.
     * Caller must pass the owner captured by the successful full load. */
    public static Snapshot refreshNative(int account, long owner, Snapshot previous) {
        if (previous == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT
                || owner <= 0 || UserConfig.getInstance(account).getClientUserId() != owner) return null;
        final String prefix = OriGramDraftIdentity.userPrefix(account, owner);
        ArrayList<Item> local = new ArrayList<>();
        for (Item item : previous.items) {
            if (!item.chatKey.startsWith(prefix)) return null;
            if (!item.isNative()) local.add(item);
        }
        Snapshot merged = OriGramNativeDraftInventory.merge(account, owner, new Snapshot(local,
                previous.payloadBytes, previous.assetBytes, previous.assetBytesComplete,
                previous.deviceWorkingBytes, previous.savedCount));
        if (previous.items.size() != merged.items.size()) return merged;
        for (int i = 0; i < merged.items.size(); i++) {
            Item before = previous.items.get(i), after = merged.items.get(i);
            if (!before.chatKey.equals(after.chatKey) || before.id != after.id || before.kind != after.kind
                    || !java.util.Objects.equals(before.revision, after.revision)
                    || !java.util.Objects.equals(before.title, after.title)) return merged;
        }
        // Unchanged projection: don't rebuild the RecyclerView or invalidate previews.
        return previous;
    }

    /** Read local attachment headers, merge live editors and return only ordinary chat IDs. */
    static void loadShortcutDialogs(int account, Consumer<java.util.Set<Long>> callback) {
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user <= 0L) {
            callback.accept(null);
            return;
        }
        final String prefix = OriGramDraftIdentity.userPrefix(account, user);
        OriGramDraftDiskQueue.loadShortcutInventory(account, user, disk -> {
            if (disk == null || UserConfig.getInstance(account).getClientUserId() != user) {
                callback.accept(null);
                return;
            }
            Snapshot merged = ChatAttachAlert.mergeOriGramLiveInventory(account, user, disk);
            java.util.Set<Long> dialogs = new java.util.HashSet<>();
            for (Item item : merged.items) {
                if (item.isNative() || item.kind == EDIT || !item.chatKey.startsWith(prefix)) continue;
                String[] parts = item.chatKey.substring(prefix.length()).split(":", -1);
                // Only the ordinary, non-topic editor is reachable by a drawer chat shortcut.
                if (parts.length != 3 || !"0".equals(parts[1]) || !"0".equals(parts[2])) continue;
                try {
                    long did = Long.parseLong(parts[0]);
                    if (did != 0L) dialogs.add(did);
                } catch (NumberFormatException ignored) {}
            }
            callback.accept(dialogs);
        });
    }

    /** Ordinary user-facing list needs only headers and revisions, not filesystem totals. */
    public static void loadOverview(int account, Consumer<Snapshot> callback) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            callback.accept(null);
            return;
        }
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId <= 0L) {
            callback.accept(null);
            return;
        }
        OriGramDraftDiskQueue.loadShortcutInventory(account, userId, snapshot -> {
            callback.accept(UserConfig.getInstance(account).getClientUserId() == userId && snapshot != null
                    ? OriGramNativeDraftInventory.merge(account, userId,
                        ChatAttachAlert.mergeOriGramLiveInventory(account, userId, snapshot)) : null);
        });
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
                    ? OriGramNativeDraftInventory.merge(account, userId,
                        ChatAttachAlert.mergeOriGramLiveInventory(account, userId, snapshot)) : null);
        });
    }
}
