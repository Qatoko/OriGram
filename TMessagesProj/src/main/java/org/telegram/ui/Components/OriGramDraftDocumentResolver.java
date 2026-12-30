package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLMethod;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

/** Resolve only explicit restore/send requests; no background scans or stale message fallback. */
final class OriGramDraftDocumentResolver {
    static void resolve(int account, List<OriGramDraftDocumentCodec.Remote> refs,
                        Consumer<ArrayList<MessageObject>> callback) {
        resolve(account, refs, false, callback);
    }

    static void resolve(int account, List<OriGramDraftDocumentCodec.Remote> refs, boolean music,
                        Consumer<ArrayList<MessageObject>> callback) {
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user == 0) { callback.accept(null); return; }
        if (refs.isEmpty()) { callback.accept(new ArrayList<>()); return; }
        LinkedHashMap<Long, ArrayList<OriGramDraftDocumentCodec.Remote>> groups = new LinkedHashMap<>();
        for (OriGramDraftDocumentCodec.Remote ref : refs) {
            groups.computeIfAbsent(ref.dialog, key -> new ArrayList<>()).add(ref);
        }
        resolveNext(account, user, refs, new ArrayList<>(groups.values()), 0,
                new LinkedHashMap<>(), music, callback);
    }

    private static void resolveNext(int account, long user, List<OriGramDraftDocumentCodec.Remote> refs,
                                    ArrayList<ArrayList<OriGramDraftDocumentCodec.Remote>> groups, int index,
                                    LinkedHashMap<String, MessageObject> resolved,
                                    boolean music, Consumer<ArrayList<MessageObject>> callback) {
        if (UserConfig.getInstance(account).getClientUserId() != user) { callback.accept(null); return; }
        if (index == groups.size()) {
            ArrayList<MessageObject> ordered = new ArrayList<>(refs.size());
            for (OriGramDraftDocumentCodec.Remote ref : refs) ordered.add(resolved.get(ref.dialog + ":" + ref.message));
            callback.accept(ordered);
            return;
        }
        ArrayList<OriGramDraftDocumentCodec.Remote> group = groups.get(index);
        OriGramDraftDocumentCodec.Remote first = group.get(0);
        MessagesController controller = MessagesController.getInstance(account);
        if (controller.isPeerNoForwards(first.dialog)) { callback.accept(null); return; }
        ArrayList<Integer> ids = new ArrayList<>();
        for (OriGramDraftDocumentCodec.Remote ref : group) {
            if (ref.channel != first.channel) { callback.accept(null); return; }
            ids.add(ref.message);
        }
        TLMethod<?> request;
        if (first.channel != 0) {
            TLGen_Chat source = controller.getChat(first.channel);
            if (source == null || !ChatObject.isChannel(source) || source.access_hash == 0) {
                callback.accept(null);
                return;
            }
            TLMethod_channels_getMessages req = new TLMethod_channels_getMessages();
            req.channel = MessagesController.getInputChannel(source);
            req.id = MessagesController.getInputMessages(ids);
            request = req;
        } else {
            TLMethod_messages_getMessages req = new TLMethod_messages_getMessages();
            req.id = MessagesController.getInputMessages(ids);
            request = req;
        }
        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    if (UserConfig.getInstance(account).getClientUserId() != user
                            || error != null || !(response instanceof TLGen_messages_Messages)) {
                        callback.accept(null);
                        return;
                    }
                    TLGen_messages_Messages result = (TLGen_messages_Messages) response;
                    for (TLGen_Chat source : result.chats) {
                        if (first.dialog == -source.id && (source.noforwards || source.migrated_to != null)) {
                            callback.accept(null);
                            return;
                        }
                    }
                    for (OriGramDraftDocumentCodec.Remote ref : group) {
                        MessageObject match = null;
                        for (TLRPC.Message message : result.messages) {
                            if (message.id != ref.message || !(message instanceof TLRPC.TL_message)
                                    || MessageObject.getDialogId(message) != ref.dialog) continue;
                            MessageObject object = new MessageObject(account, message, false, false);
                            if (ref.matches(object, account, music)) match = object;
                            break;
                        }
                        if (match == null) { callback.accept(null); return; }
                        resolved.put(ref.dialog + ":" + ref.message, match);
                    }
                    resolveNext(account, user, refs, groups, index + 1, resolved, music, callback);
                }));
    }

    private OriGramDraftDocumentResolver() {}
}
