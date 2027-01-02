package org.telegram.ui.Components;

import android.text.TextUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/** Server transaction for a published album. No UI and no delete/resend. */
public final class OriGramPublishedAlbumReorder {
    private final int account;
    private final long dialogId;
    private final TLGen_Chat chat;
    private final MessagesController controller;
    private final ArrayList<Slot> slots = new ArrayList<>(), order = new ArrayList<>();
    private final ArrayList<Integer> applied = new ArrayList<>();
    private final ArrayList<Payload> original = new ArrayList<>(), desired = new ArrayList<>();
    private final Completion completion;
    private boolean rollbackFailed, completed;
    private static final java.util.HashSet<String> activeAlbums = new java.util.HashSet<>();
    private final String albumKey;
    private final ArrayList<TLGen_Updates> pendingUpdates = new ArrayList<>();

    private static String key(int account, long did, long groupId) {
        return account + ":" + did + ":" + groupId;
    }

    public static boolean isBusy(int account, long did, long groupId) {
        synchronized (activeAlbums) {
            return activeAlbums.contains(key(account, did, groupId));
        }
    }

    public interface Completion { void complete(int errorString); }

    public static boolean apply(int account, long did, TLGen_Chat chat, MessageObject.GroupedMessages group,
                                List<MessageObject> reordered, Completion completion) {
        if (!canReorder(group, chat, did) || reordered == null
                || reordered.size() != group.messages.size()
                || !group.messages.containsAll(reordered)
                || new java.util.HashSet<>(reordered).size() != reordered.size()) return false;
        final OriGramPublishedAlbumReorder tx = new OriGramPublishedAlbumReorder(account, did, chat, group, reordered, completion);
        if (tx.order.equals(tx.slots)) return false;
        synchronized (activeAlbums) {
            if (!activeAlbums.add(tx.albumKey)) return false;
        }
        tx.startSave();
        return true;
    }

    private OriGramPublishedAlbumReorder(int account, long did, TLGen_Chat chat,
            MessageObject.GroupedMessages group, List<MessageObject> reordered, Completion completion) {
        this.account = account;
        this.dialogId = did;
        this.chat = chat;
        this.completion = completion;
        albumKey = key(account, did, group.messages.get(0).getGroupId());
        controller = MessagesController.getInstance(account);
        final HashMap<MessageObject, Slot> mapping = new HashMap<>();
        for (MessageObject msg : group.messages) {
            Slot slot = new Slot(msg);
            slots.add(slot);
            mapping.put(msg, slot);
        }
        Collections.sort(slots, (a, b) -> Integer.compare(a.id, b.id));
        for (MessageObject msg : reordered) order.add(mapping.get(msg));
    }

    private static int kind(MessageObject msg) {
        if (msg == null || msg.messageOwner == null || msg.messageOwner.media == null
                || msg.isLivePhoto() || msg.isEphemeral() || msg.isSecretMedia() || msg.isSponsored()
                || msg.messageOwner.noforwards || msg.messageOwner.media.ttl_seconds != 0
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

    private static long mediaId(TLRPC.Message msg) {
        if (msg == null || msg.media == null) return 0;
        if (msg.media instanceof TLRPC.TL_messageMediaPhoto && msg.media.photo != null) return msg.media.photo.id;
        if (msg.media instanceof TLRPC.TL_messageMediaDocument && msg.media.document != null) return msg.media.document.id;
        return 0;
    }

    private static final class Slot {
        final MessageObject preview;
        final int id, editDate;
        final long groupId, mediaId;
        final String caption;
        final int mediaKind;
        Slot(MessageObject msg) {
            preview = msg;
            id = msg.getId();
            editDate = msg.messageOwner.edit_date;
            groupId = msg.messageOwner.grouped_id;
            mediaId = mediaId(msg.messageOwner);
            caption = msg.messageOwner.message;
            mediaKind = kind(msg);
        }
        boolean matches(TLRPC.Message fresh) {
            return fresh != null && fresh.id == id && fresh.grouped_id == groupId
                    && fresh.edit_date == editDate && mediaId(fresh) == mediaId
                    && TextUtils.equals(caption, fresh.message);
        }
    }

    private static final class Payload {
        final TLRPC.InputMedia media;
        final String caption;
        final ArrayList<TLRPC.MessageEntity> entities;
        final boolean invert;
        Payload(TLRPC.InputMedia media, TLRPC.Message msg) {
            this.media = media;
            caption = msg.message == null ? "" : msg.message;
            entities = msg.entities == null ? new ArrayList<>() : new ArrayList<>(msg.entities);
            invert = msg.invert_media;
        }
    }

    private static TLGen_InputPhoto inputPhoto(TLRPC.Photo photo) {
        if (photo == null || photo.access_hash == 0 || photo.file_reference == null || photo.file_reference.length == 0) return null;
        final TLGen_InputPhoto input = new TLGen_InputPhoto_inputPhoto();
        input.id = photo.id;
        input.access_hash = photo.access_hash;
        input.file_reference = photo.file_reference.clone();
        return input;
    }

    private static Payload payload(TLRPC.Message msg) {
        final TLRPC.MessageMedia m = msg.media;
        if (m instanceof TLRPC.TL_messageMediaPhoto) {
            final TLGen_InputPhoto photo = inputPhoto(m.photo);
            if (photo == null) return null;
            final TLRPC.TL_inputMediaPhoto media = new TLRPC.TL_inputMediaPhoto();
            media.id = photo;
            media.spoiler = m.spoiler;
            return new Payload(media, msg);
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
            return new Payload(media, msg);
        }
        return null;
    }

    private void startSave() {
        final ArrayList<Integer> ids = new ArrayList<>();
        for (Slot slot : slots) ids.add(slot.id);
        final org.telegram.tgnet.TLMethod<?> request;
        if (ChatObject.isChannel(chat)) {
            TLMethod_channels_getMessages req = new TLMethod_channels_getMessages();
            req.channel = MessagesController.getInputChannel(chat);
            req.id = MessagesController.getInputMessages(ids);
            request = req;
        } else {
            TLMethod_messages_getMessages req = new TLMethod_messages_getMessages();
            req.id = MessagesController.getInputMessages(ids);
            request = req;
        }
        // Both methods return messages.Messages; use their common TLMethod type.
        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    if (error != null || !(response instanceof TLGen_messages_Messages)) {
                        finishFailure(R.string.OriGramPublishedAlbumReorderChanged);
                        return;
                    }
                    final HashMap<Integer, TLRPC.Message> fetched = new HashMap<>();
                    for (TLRPC.Message msg : ((TLGen_messages_Messages) response).messages) fetched.put(msg.id, msg);
                    final HashMap<Slot, Payload> bySlot = new HashMap<>();
                    original.clear();
                    desired.clear();
                    for (Slot slot : slots) {
                        TLRPC.Message fresh = fetched.get(slot.id);
                        if (!slot.matches(fresh) || !MessageObject.canEditMessage(account, fresh, chat, false)) {
                            finishFailure(R.string.OriGramPublishedAlbumReorderChanged);
                            return;
                        }
                        Payload data = payload(fresh);
                        if (data == null) {
                            finishFailure(R.string.OriGramPublishedAlbumReorderChanged);
                            return;
                        }
                        bySlot.put(slot, data);
                        original.add(data);
                    }
                    for (Slot slot : order) desired.add(bySlot.get(slot));
                    applied.clear();
                    rollbackFailed = false;
                    applyNext(0);
                }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private void applyNext(int index) {
        while (index < slots.size() && order.get(index) == slots.get(index)) index++;
        if (index >= slots.size()) {
            finish(0);
            return;
        }
        final int i = index;
        sendEdit(i, desired.get(i), (ok, changed) -> {
            if (ok) {
                if (changed) applied.add(i);
                applyNext(i + 1);
            } else {
                rollback(applied.size() - 1);
            }
        });
    }

    private void rollback(int index) {
        if (index < 0) {
            finishFailure(rollbackFailed ? R.string.OriGramPublishedAlbumReorderPartial : R.string.OriGramPublishedAlbumReorderFailed);
            return;
        }
        final int slot = applied.get(index);
        sendEdit(slot, original.get(slot), (ok, changed) -> {
            if (!ok) rollbackFailed = true;
            rollback(index - 1);
        });
    }

    private interface EditResult { void complete(boolean ok, boolean changed); }

    private void sendEdit(int i, Payload data, EditResult done) {
        final TLMethod_messages_editMessage req = new TLMethod_messages_editMessage();
        req.peer = controller.getInputPeer(dialogId);
        if (req.peer == null) {
            done.complete(false, false);
            return;
        }
        req.id = slots.get(i).id;
        req.media = data.media;
        req.message = data.caption;
        req.entities = data.entities;
        req.invert_media = data.invert;
        req.flags |= 16384 | 2048 | 8;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    if (error == null && response instanceof TLGen_Updates) {
                        // Do not render the intermediate permutation (it may contain
                        // two copies of a media item). Preserve the server's update order.
                        pendingUpdates.add((TLGen_Updates) response);
                        done.complete(true, true);
                    } else if (error != null && "MESSAGE_NOT_MODIFIED".equals(error.text)) {
                        done.complete(true, false);
                    } else {
                        // A transport/server failure may be ambiguous: do not claim a
                        // complete restoration if the server could have applied the edit.
                        if (error == null || error.code < 0 || error.code >= 500) rollbackFailed = true;
                        done.complete(false, false);
                    }
                }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private void finishFailure(int resId) {
        finish(resId);
    }

    private void finish(int errorString) {
        if (completed) return;
        completed = true;
        final ArrayList<TLGen_Updates> updates = new ArrayList<>(pendingUpdates);
        pendingUpdates.clear();
        // Keep pts ordering and the standard update pipeline. Submit the responses
        // together only after the last edit or rollback has been acknowledged.
        org.telegram.messenger.Utilities.stageQueue.postRunnable(() -> {
            try {
                for (TLGen_Updates update : updates) controller.processUpdates(update, false);
            } finally {
                AndroidUtilities.runOnUIThread(() -> {
                    synchronized (activeAlbums) { activeAlbums.remove(albumKey); }
                    completion.complete(errorString);
                });
            }
        });
    }
}
