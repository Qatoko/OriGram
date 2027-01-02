package org.telegram.ui.Components;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;

/** Two-slot media exchange, following SlopGram PublishedAlbumSwap.
 * Captions, entities, replies and reactions stay on their original messages.
 * Every edit is followed by a server read before deciding on recovery. */
public final class OriGramPublishedAlbumReorder {
    private static final HashMap<String, OriGramPublishedAlbumReorder> activeExchanges = new HashMap<>();
    private final int account;
    private final long dialogId;
    private final TLGen_Chat chat;
    private final MessagesController controller;
    private final Item a, b;
    private Item originalA, originalB;
    private final ArrayList<Integer> ids;
    private final ArrayList<TLGen_Updates> updates = new ArrayList<>();
    private final Completion completion;
    private final String key;
    private boolean done, edited;

    public interface Completion { void complete(int errorString); }
    private interface PairResult { void complete(Item left, Item right); }
    private enum Phase { FIRST, SECOND, SECOND_RETRY, ROLLBACK, ROLLBACK_RETRY, FINAL }

    private static String key(int account, long did) { return account + ":" + did; }
    public static boolean isBusy(int account, long did) {
        synchronized (activeExchanges) { return activeExchanges.containsKey(key(account, did)); }
    }

    /** Storage must not evict files while a two-slot exchange is being applied. */
    public static boolean isExchangingSlot(int account, long did, int mid) {
        synchronized (activeExchanges) {
            OriGramPublishedAlbumReorder tx = activeExchanges.get(key(account, did));
            return tx != null && (tx.a.id == mid || tx.b.id == mid);
        }
    }

    private static int kind(MessageObject msg) {
        if (msg == null || msg.messageOwner == null || msg.messageOwner.media == null
                || msg.isLivePhoto() || msg.isEphemeral() || msg.isSecretMedia() || msg.isSponsored()
                || msg.messageOwner.noforwards || msg.isHiddenSensitive() || msg.hasMediaSpoilers()
                || msg.messageOwner.ttl != 0 || msg.messageOwner.media.ttl_seconds != 0
                || msg.messageOwner.media.video_cover != null || msg.messageOwner.media.video_timestamp != 0
                || !msg.canEditMedia()) return 0;
        if (msg.messageOwner.media instanceof TLRPC.TL_messageMediaPhoto && msg.getPhoto() != null
                && msg.getPhoto().access_hash != 0) return 1;
        if (!(msg.messageOwner.media instanceof TLRPC.TL_messageMediaDocument)
                || msg.getDocument() == null || msg.getDocument().access_hash == 0) return 0;
        if (msg.isVideo()) return 1;
        if (msg.isMusic()) return 2;
        if (msg.isDocument()) return 3;
        return 0;
    }

    public static boolean canLift(MessageObject msg, TLGen_Chat chat, long did) {
        return msg != null && msg.messageOwner != null && msg.getId() > 0 && !msg.scheduled
                && msg.getDialogId() == did && !msg.isSending() && !msg.isEditing()
                && msg.canEditMessage(chat) && kind(msg) != 0;
    }

    public static boolean canExchange(MessageObject first, MessageObject second, TLGen_Chat chat, long did) {
        return canLift(first, chat, did) && canLift(second, chat, did)
                && first.getId() != second.getId() && kind(first) == kind(second);
    }

    public static boolean canReorder(MessageObject.GroupedMessages group, TLGen_Chat chat, long did) {
        if (group == null || group.messages.size() < 2 || group.messages.size() > 10) return false;
        int kind = 0;
        long groupId = 0;
        for (MessageObject msg : group.messages) {
            if (msg == null || msg.messageOwner == null || msg.getId() <= 0 || msg.scheduled
                    || msg.getDialogId() != did || msg.messageOwner.grouped_id == 0
                    || msg.isSending() || msg.isEditing() || !msg.canEditMessage(chat)) return false;
            final int itemKind = kind(msg);
            if (itemKind == 0 || kind != 0 && itemKind != kind) return false;
            if (groupId != 0 && groupId != msg.messageOwner.grouped_id) return false;
            groupId = msg.messageOwner.grouped_id;
            kind = itemKind;
        }
        return true;
    }


    private static final class Item {
        final int id, type;
        final long mediaId, groupId;
        final boolean spoiler;
        final TLRPC.InputMedia input;
        Item(TLRPC.Message msg, boolean prepare) {
            id = msg.id;
            groupId = msg.grouped_id;
            TLRPC.MessageMedia m = msg.media;
            if (m == null || m.ttl_seconds != 0 || m.live_photo || m.video_cover != null || m.video_timestamp != 0)
                throw new IllegalArgumentException("unsupported media");
            if (m instanceof TLRPC.TL_messageMediaPhoto && m.photo != null) {
                type = 1; mediaId = m.photo.id;
            } else if (m instanceof TLRPC.TL_messageMediaDocument && m.document != null) {
                type = 2; mediaId = m.document.id;
            } else throw new IllegalArgumentException("unsupported media");
            spoiler = m.spoiler;
            input = prepare ? payload(msg) : null;
            if (prepare && input == null) throw new IllegalArgumentException("file reference");
        }
        boolean same(Item other) {
            return other != null && type == other.type && mediaId == other.mediaId && spoiler == other.spoiler;
        }
    }

    public static boolean exchange(int account, long did, TLGen_Chat chat,
                                   MessageObject first, MessageObject second, Completion completion) {
        if (!canExchange(first, second, chat, did)) return false;
        final OriGramPublishedAlbumReorder tx;
        try { tx = new OriGramPublishedAlbumReorder(account, did, chat, first, second, completion); }
        catch (RuntimeException e) { return false; }
        synchronized (activeExchanges) {
            if (activeExchanges.containsKey(tx.key)) return false;
            activeExchanges.put(tx.key, tx);
        }
        tx.fetch(true, (left, right) -> {
            if (left == null || !left.same(tx.a) || !right.same(tx.b)) {
                tx.finish(R.string.OriGramPublishedAlbumReorderChanged);
            } else if (left.same(right)) {
                tx.finish(0);
            } else {
                tx.originalA = left; tx.originalB = right;
                tx.edit(left, right, Phase.FIRST);
            }
        });
        return true;
    }

    private OriGramPublishedAlbumReorder(int account, long did, TLGen_Chat chat, MessageObject first,
                                         MessageObject second, Completion completion) {
        this.account = account; dialogId = did; this.chat = chat; this.completion = completion;
        key = key(account, did);
        controller = MessagesController.getInstance(account);
        a = new Item(first.messageOwner, false); b = new Item(second.messageOwner, false);
        ids = new ArrayList<>(Arrays.asList(a.id, b.id));
    }

    private static TLGen_InputPhoto inputPhoto(TLRPC.Photo photo) {
        if (photo == null || photo.access_hash == 0 || photo.file_reference == null || photo.file_reference.length == 0) return null;
        final TLGen_InputPhoto input = new TLGen_InputPhoto_inputPhoto();
        input.id = photo.id;
        input.access_hash = photo.access_hash;
        input.file_reference = photo.file_reference.clone();
        return input;
    }

    private static TLRPC.InputMedia payload(TLRPC.Message msg) {
        final TLRPC.MessageMedia m = msg.media;
        if (m instanceof TLRPC.TL_messageMediaPhoto) {
            final TLGen_InputPhoto photo = inputPhoto(m.photo);
            if (photo == null) return null;
            final TLRPC.TL_inputMediaPhoto media = new TLRPC.TL_inputMediaPhoto();
            media.id = photo;
            media.spoiler = m.spoiler;
            return media;
        }
        if (m instanceof TLRPC.TL_messageMediaDocument && m.document != null) {
            final TLRPC.Document doc = m.document;
            if (doc.access_hash == 0 || doc.file_reference == null || doc.file_reference.length == 0) return null;
            final TLRPC.TL_inputMediaDocument media = new TLRPC.TL_inputMediaDocument();
            media.id = new TLGen_InputDocument_inputDocument();
            media.id.id = doc.id;
            media.id.access_hash = doc.access_hash;
            media.id.file_reference = doc.file_reference.clone();
            media.spoiler = m.spoiler;
            if (m.video_cover != null) {
                media.video_cover = inputPhoto(m.video_cover);
                if (media.video_cover == null) return null;
                media.flags |= 8;
            }
            if ((m.flags & 1024) != 0) {
                media.video_timestamp = m.video_timestamp;
                media.flags |= 16;
            }
            return media;
        }
        return null;
    }


    private void fetch(boolean prepare, PairResult callback) {
        try {
            final org.telegram.tgnet.TLMethod<?> request;
            if (ChatObject.isChannel(chat)) {
                TLMethod_channels_getMessages req = new TLMethod_channels_getMessages();
                req.channel = MessagesController.getInputChannel(chat);
                req.id = MessagesController.getInputMessages(ids); request = req;
            } else {
                TLMethod_messages_getMessages req = new TLMethod_messages_getMessages();
                req.id = MessagesController.getInputMessages(ids); request = req;
            }
            ConnectionsManager.getInstance(account).sendRequest(request, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    if (done) return;
                    Item left = null, right = null;
                    try {
                        if (error == null && response instanceof TLGen_messages_Messages) {
                            for (TLRPC.Message msg : ((TLGen_messages_Messages) response).messages) {
                                if (MessageObject.getDialogId(msg) != dialogId || msg.noforwards || msg.ttl != 0
                                        || prepare && !MessageObject.canEditMessage(account, msg, chat, false)) continue;
                                if (msg.id == a.id && msg.grouped_id == a.groupId) left = new Item(msg, prepare);
                                if (msg.id == b.id && msg.grouped_id == b.groupId) right = new Item(msg, prepare);
                            }
                        }
                    } catch (RuntimeException ignored) { left = right = null; }
                    callback.complete(left != null && right != null ? left : null, right);
                }), ConnectionsManager.RequestFlagFailOnServerErrors);
        } catch (RuntimeException e) { callback.complete(null, null); }
    }

    private void edit(Item slot, Item media, Phase next) {
        edited = true;
        try {
            TLMethod_messages_editMessage req = new TLMethod_messages_editMessage();
            req.peer = controller.getInputPeer(dialogId);
            req.id = slot.id;
            req.media = media.input;
            req.flags |= 16384;
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    if (done) return;
                    if (error == null && response instanceof TLGen_Updates) updates.add((TLGen_Updates) response);
                    verify(next, 0);
                }), ConnectionsManager.RequestFlagFailOnServerErrors);
        } catch (RuntimeException e) { verify(next, 0); }
    }

    private void verify(Phase phase, int attempt) {
        fetch(false, (left, right) -> {
            if (left == null) {
                if (attempt == 0) AndroidUtilities.runOnUIThread(() -> verify(phase, 1), 800);
                else finish(R.string.OriGramPublishedAlbumReorderPartial);
                return;
            }
            if (left.same(originalB) && right.same(originalA)) { finish(0); return; }
            if (left.same(originalA) && right.same(originalB)) {
                finish(R.string.OriGramPublishedAlbumReorderFailed); return;
            }
            boolean duplicateA = left.same(originalA) && right.same(originalA);
            boolean duplicateB = left.same(originalB) && right.same(originalB);
            if (!duplicateA && !duplicateB) { finish(R.string.OriGramPublishedAlbumReorderPartial); return; }
            switch (phase) {
                case FIRST:
                case SECOND:
                    edit(duplicateA ? originalA : originalB, duplicateA ? originalB : originalA,
                            phase == Phase.FIRST ? Phase.SECOND : Phase.SECOND_RETRY);
                    break;
                case SECOND_RETRY:
                case ROLLBACK_RETRY:
                    edit(duplicateA ? originalB : originalA, duplicateA ? originalB : originalA,
                            phase == Phase.SECOND_RETRY ? Phase.ROLLBACK : Phase.FINAL);
                    break;
                case ROLLBACK:
                    AndroidUtilities.runOnUIThread(() -> verify(Phase.ROLLBACK_RETRY, 0), 800);
                    break;
                default: finish(R.string.OriGramPublishedAlbumReorderPartial);
            }
        });
    }

    private void finish(int error) {
        if (done) return;
        done = true;
        Utilities.stageQueue.postRunnable(() -> {
            try { for (TLGen_Updates update : updates) controller.processUpdates(update, false); }
            finally {
                AndroidUtilities.runOnUIThread(() -> {
                    if (edited || error == R.string.OriGramPublishedAlbumReorderChanged)
                        controller.reloadMessages(ids, dialogId, 0);
                    // Keep the reservation until the edit writes already queued by processUpdates
                    // have finished, so single-message exchanges also retain their media cache.
                    org.telegram.messenger.MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() ->
                        AndroidUtilities.runOnUIThread(() -> {
                            synchronized (activeExchanges) { activeExchanges.remove(key); }
                            completion.complete(error);
                        }));
                });
            }
        });
    }
}
