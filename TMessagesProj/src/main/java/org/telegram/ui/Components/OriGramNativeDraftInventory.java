package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.text.TextUtils;
import androidx.collection.LongSparseArray;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Projection of Telegram-owned drafts. These rows never enter the OriGram DB or attachment slots. */
final class OriGramNativeDraftInventory {
    private static String textRevision(TLGen_DraftMessage draft) {
        return draft.date + ":" + System.identityHashCode(draft) + ":" + Objects.hashCode(draft.message);
    }

    private static String voiceRevision(MediaDataController.DraftVoice draft) {
        return System.identityHashCode(draft) + ":" + draft.recordTimeCount + ":" + draft.left + ":" + draft.right + ":" + draft.once;
    }

    static boolean visibleText(TLGen_DraftMessage draft) {
        return draft != null && !(draft instanceof TLGen_DraftMessage_draftMessageEmpty)
                && (!TextUtils.isEmpty(draft.message) || draft.reply_to != null || draft.rich_message != null
                    || draft.effect != 0 || draft.suggested_post != null);
    }

    /** Shared masking for both the short list title and the full read-only preview.
     * With a malformed spoiler entity, fail closed rather than show hidden text. */
    private static String safeDraftText(TLGen_DraftMessage draft, int limit) {
        if (TextUtils.isEmpty(draft.message)) return "";
        int length = draft.message.length();
        int end = Math.min(length, limit);
        if (end < length && end > 0 && Character.isHighSurrogate(draft.message.charAt(end - 1))) end--;
        StringBuilder safe = new StringBuilder(draft.message.substring(0, end));
        if (draft.entities != null) {
            for (TLRPC.MessageEntity entity : draft.entities) {
                if (!(entity instanceof TLRPC.TL_messageEntitySpoiler)) continue;
                if (entity.offset < 0 || entity.offset > length || entity.length < 0
                        || entity.length > length - entity.offset) {
                    for (int i = 0; i < safe.length(); i++) safe.setCharAt(i, '\u2588');
                    break;
                }
                int stop = Math.min(end, entity.offset + entity.length);
                for (int i = entity.offset; i < stop; i++) safe.setCharAt(i, '\u2588');
            }
        }
        if (end < length) safe.append('…');
        return safe.toString();
    }

    private static String draftTitle(TLGen_DraftMessage draft) {
        // Only a bounded, already masked fragment is retained by the inventory.
        String text = OriGramDraftPresentation.oneLine(safeDraftText(draft, 80), 81);
        return text.isEmpty() ? null : text;
    }

    static OriGramDraftInventory.Snapshot merge(int account, long user, OriGramDraftInventory.Snapshot local) {
        MediaDataController controller = MediaDataController.getInstance(account);
        ArrayList<OriGramDraftInventory.Item> items = new ArrayList<>(local.items);
        LongSparseArray<LongSparseArray<TLGen_DraftMessage>> dialogs = controller.getDrafts();
        for (int i = 0; i < dialogs.size(); i++) {
            long dialog = dialogs.keyAt(i);
            if (dialog == 0 || DialogObject.isEncryptedDialog(dialog)) continue;
            LongSparseArray<TLGen_DraftMessage> threads = dialogs.valueAt(i);
            for (int j = 0; threads != null && j < threads.size(); j++) {
                TLGen_DraftMessage draft = threads.valueAt(j);
                if (!visibleText(draft)) continue;
                String key = OriGramDraftIdentity.chatKey(account, user, dialog, threads.keyAt(j), 0);
                items.add(new OriGramDraftInventory.Item(key, -1, OriGramDraftInventory.NATIVE_TEXT, 1, 0,
                        draftTitle(draft), -1, -1, OriGramDraftInventory.State.NATIVE, false, textRevision(draft)));
            }
        }
        java.util.Map<String, MediaDataController.DraftVoice> voices = controller.getOriGramDraftVoices();
        for (java.util.Map.Entry<String, MediaDataController.DraftVoice> entry : voices.entrySet()) {
            MediaDataController.DraftVoice draft = entry.getValue();
            if (draft == null) continue;
            if (draft.oriGramOwner == 0) {
                // Older native rows only contain a one-way hash of dialog/topic.
                // Do not guess ownership or display the original path/recording.
                String key = OriGramDraftIdentity.userPrefix(account, user) + "0:voice:" + entry.getKey();
                items.add(new OriGramDraftInventory.Item(key, -2, OriGramDraftInventory.NATIVE_VOICE, 1, 0,
                        null, -1, -1, OriGramDraftInventory.State.NATIVE, false, null));
            } else if (draft.oriGramOwner == user && draft.oriGramDialog != 0
                    && !DialogObject.isEncryptedDialog(draft.oriGramDialog)) {
                String key = OriGramDraftIdentity.chatKey(account, user, draft.oriGramDialog, draft.oriGramTopic, 0);
                items.add(new OriGramDraftInventory.Item(key, -2, OriGramDraftInventory.NATIVE_VOICE, 1, 0,
                        null, -1, -1, OriGramDraftInventory.State.NATIVE, false, voiceRevision(draft)));
            }
        }
        items.sort(Comparator.comparing((OriGramDraftInventory.Item item) -> item.chatKey));
        return new OriGramDraftInventory.Snapshot(items, local.payloadBytes, local.assetBytes,
                local.assetBytesComplete, local.deviceWorkingBytes, local.savedCount);
    }

    static long[] target(int account, OriGramDraftInventory.Item item) {
        if (item == null || !item.isNative() || item.revision == null) return null;
        long user = UserConfig.getInstance(account).getClientUserId();
        try {
            String[] parts = item.chatKey.split(":", -1);
            if (parts.length != 5 || user == 0 || Integer.parseInt(parts[0]) != account
                    || Long.parseLong(parts[1]) != user || !"0".equals(parts[4])) return null;
            long dialog = Long.parseLong(parts[2]), topic = Long.parseLong(parts[3]);
            if (dialog == 0 || DialogObject.isEncryptedDialog(dialog)) return null;
            MediaDataController controller = MediaDataController.getInstance(account);
            if (item.kind == OriGramDraftInventory.NATIVE_TEXT) {
                TLGen_DraftMessage draft = controller.getDraft(dialog, topic);
                if (!visibleText(draft) || !item.revision.equals(textRevision(draft))) return null;
            } else {
                MediaDataController.DraftVoice draft = controller.getDraftVoice(dialog, topic);
                if (draft == null || draft.oriGramOwner != user || !item.revision.equals(voiceRevision(draft))) return null;
            }
            return new long[]{dialog, topic};
        } catch (RuntimeException error) {
            return null;
        }
    }

    static OriGramDraftInventory.Preview preview(int account, OriGramDraftInventory.Item item) {
        long[] target = target(account, item);
        if (target == null) return null;
        MediaDataController controller = MediaDataController.getInstance(account);
        List<OriGramDraftInventory.PreviewLine> lines = new ArrayList<>();
        boolean missing = false;
        if (item.kind == OriGramDraftInventory.NATIVE_TEXT) {
            TLGen_DraftMessage draft = controller.getDraft(target[0], target[1]);
            if (!TextUtils.isEmpty(draft.message)) {
                lines.add(new OriGramDraftInventory.PreviewLine(safeDraftText(draft, Integer.MAX_VALUE), null, false, false, 0));
            }
            if (draft.reply_to != null && draft.reply_to.reply_to_msg_id != 0) {
                // The original reply/quote stays in Telegram's native editor.
                lines.add(new OriGramDraftInventory.PreviewLine("#" + draft.reply_to.reply_to_msg_id, null, false, false, 0));
            }
        } else {
            MediaDataController.DraftVoice draft = controller.getDraftVoice(target[0], target[1]);
            long seconds = Math.max(0, draft.recordTimeCount / 1000);
            String duration = String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
            lines.add(new OriGramDraftInventory.PreviewLine(duration, null, false, false, 0));
            missing = draft.path == null || !new java.io.File(draft.path).isFile();
        }
        return new OriGramDraftInventory.Preview(lines, 0, missing);
    }

    private OriGramNativeDraftInventory() {}
}
