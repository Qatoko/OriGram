package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * Published albums have no reorder RPC. Keep the existing message IDs and edit
 * their media/captions instead. The editor never participates in chat selection.
 * Refetch every slot before sending, never delete/resend, and attempt to restore
 * acknowledged edits on failure. Server edits are not an atomic transaction.
 */
public final class OriGramPublishedAlbumReorderSheet extends BottomSheet {
    private final int account;
    private final long dialogId;
    private final TLGen_Chat chat;
    private final Theme.ResourcesProvider provider;
    private final MessagesController controller;
    private final ArrayList<Slot> slots = new ArrayList<>();
    private final ArrayList<Slot> order = new ArrayList<>();
    private final ArrayList<Integer> applied = new ArrayList<>();
    private final ArrayList<Payload> original = new ArrayList<>(), desired = new ArrayList<>();
    private final TextView save, status;
    private final ItemTouchHelper dragHelper;
    private final RowsAdapter adapter;
    private boolean busy, failed, rollbackFailed;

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

    public OriGramPublishedAlbumReorderSheet(Context context, int account, long dialogId,
            TLGen_Chat chat, MessageObject.GroupedMessages group, Theme.ResourcesProvider provider) {
        super(context, false, provider);
        this.account = account;
        this.dialogId = dialogId;
        this.chat = chat;
        this.provider = provider;
        controller = MessagesController.getInstance(account);
        for (MessageObject msg : group.messages) slots.add(new Slot(msg));
        Collections.sort(slots, (a, b) -> Integer.compare(a.id, b.id));
        order.addAll(slots);

        OriGramSettingsCapsules.configureCompactControlSheet(this, provider);
        setCanDismissWithSwipe(false);
        setCanDismissWithTouchOutside(false);
        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(6), dp(12), dp(8));
        OriGramSettingsCapsules.addControlSheetTitle(content, provider, getString(R.string.OriGramPublishedAlbumReorder));
        status = new TextView(context);
        status.setTextSize(13);
        status.setTextColor(OriGramSettingsCapsules.secondaryTextColor(provider));
        status.setGravity(Gravity.CENTER);
        status.setText(getString(R.string.OriGramPublishedAlbumReorderHint));
        status.setPadding(dp(8), dp(4), dp(8), dp(10));
        content.addView(status, new LinearLayout.LayoutParams(-1, -2));

        final RecyclerView list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setItemAnimator(new androidx.recyclerview.widget.DefaultItemAnimator());
        adapter = new RowsAdapter();
        list.setAdapter(adapter);
        int height = Math.min(dp(64) * slots.size(), Math.max(dp(128), AndroidUtilities.displaySize.y / 2));
        content.addView(list, new LinearLayout.LayoutParams(-1, height));
        dragHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean isLongPressDragEnabled() { return false; }
            @Override public boolean isItemViewSwipeEnabled() { return false; }
            @Override public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder holder) {
                return busy || failed ? 0 : super.getMovementFlags(rv, holder);
            }
            @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                    @NonNull RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (busy || failed || a < 0 || b < 0 || a >= order.size() || b >= order.size()) return false;
                order.add(b, order.remove(a));
                adapter.notifyItemMoved(a, b);
                updateSave();
                return true;
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {}
        });
        dragHelper.attachToRecyclerView(list);

        save = button(context, getString(R.string.Save), true);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, dp(48));
        buttonParams.topMargin = dp(8);
        content.addView(save, buttonParams);
        save.setOnClickListener(v -> {
            if (busy || failed || order.equals(slots)) return;
            new AlertDialog.Builder(context, provider)
                    .setTitle(getString(R.string.OriGramPublishedAlbumReorder))
                    .setMessage(getString(R.string.OriGramPublishedAlbumReorderConfirm))
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .setPositiveButton(getString(R.string.Save), (d, which) -> startSave())
                    .show();
        });
        TextView cancel = button(context, getString(R.string.Cancel), false);
        content.addView(cancel, new LinearLayout.LayoutParams(-1, dp(44)));
        cancel.setOnClickListener(v -> { if (!busy) dismiss(); });
        setCustomView(content);
        updateSave();
    }

    private TextView button(Context context, CharSequence label, boolean primary) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(16);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(AndroidUtilities.bold());
        view.setTextColor(primary ? Theme.getColor(Theme.key_featuredStickers_buttonText, provider)
                : Theme.getColor(Theme.key_dialogTextBlack, provider));
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(20),
                primary ? Theme.getColor(Theme.key_featuredStickers_addButton, provider) : Color.TRANSPARENT,
                Theme.getColor(Theme.key_listSelector, provider), Color.BLACK));
        return view;
    }

    private void updateSave() {
        final boolean enabled = !busy && !failed && !order.equals(slots);
        save.setEnabled(enabled);
        save.setAlpha(enabled || busy ? 1f : .45f);
        save.setText(getString(busy ? R.string.OriGramPublishedAlbumReorderSaving : R.string.Save));
    }

    @Override public void onBackPressed() {
        if (!busy) super.onBackPressed();
    }

    private final class Row extends RecyclerView.ViewHolder {
        final BackupImageView preview;
        final TextView label;
        final ImageView handle;
        Row(LinearLayout root) {
            super(root);
            preview = new BackupImageView(root.getContext());
            preview.getImageReceiver().setCurrentAccount(account);
            preview.setRoundRadius(dp(10));
            root.addView(preview, new LinearLayout.LayoutParams(dp(48), dp(48)));
            label = new TextView(root.getContext());
            label.setTextSize(14);
            label.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
            label.setGravity(Gravity.CENTER_VERTICAL);
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            lp.setMarginStart(dp(10));
            root.addView(label, lp);
            handle = new ImageView(root.getContext());
            handle.setImageResource(R.drawable.tabs_reorder);
            handle.setColorFilter(Theme.getColor(Theme.key_dialogTextBlack, provider));
            handle.setScaleType(ImageView.ScaleType.CENTER);
            handle.setContentDescription(getString(R.string.OriGramPublishedAlbumReorderHandle));
            root.addView(handle, new LinearLayout.LayoutParams(dp(44), -1));
            handle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !busy && !failed) {
                    dragHelper.startDrag(this);
                    return true;
                }
                return false;
            });
        }
        void bind(Slot slot) {
            final MessageObject msg = slot.preview;
            final TLRPC.Photo photo = msg.getPhoto();
            final TLRPC.Document doc = msg.getDocument();
            ImageLocation location = null;
            if (photo != null && photo.sizes != null) {
                TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, 90);
                if (thumb != null) location = ImageLocation.getForPhoto(thumb, photo);
            } else if (doc != null && doc.thumbs != null) {
                TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(doc.thumbs, 90);
                if (thumb != null) location = ImageLocation.getForDocument(thumb, doc);
            }
            if (location != null) {
                preview.setImage(location, "48_48", (Drawable) null, msg);
            } else {
                preview.setImageResource(msg.isMusic() ? R.drawable.msg_music : R.drawable.msg_file,
                        Theme.getColor(Theme.key_dialogTextBlack, provider));
            }
            final String title;
            if (msg.isMusic()) {
                title = msg.getMusicTitle();
            } else if (msg.isVideo()) {
                title = getString(R.string.AttachVideo);
            } else if (photo != null) {
                title = getString(R.string.AttachPhoto);
            } else {
                title = doc == null ? getString(R.string.AttachDocument) : FileLoader.getDocumentFileName(doc);
            }
            String name = TextUtils.isEmpty(title) ? getString(R.string.AttachDocument) : title;
            if (TextUtils.isEmpty(slot.caption)) {
                if (slot.mediaKind == 1) name += " " + (slots.indexOf(slot) + 1);
            } else {
                name += "\n" + slot.caption;
            }
            label.setText(name);
        }
    }

    private final class RowsAdapter extends RecyclerView.Adapter<Row> {
        @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout root = new LinearLayout(parent.getContext());
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp(8), dp(4), dp(4), dp(4));
            root.setBackground(Theme.createRoundRectDrawable(dp(14), OriGramSettingsCapsules.sectionSurfaceColor(provider)));
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, dp(60));
            lp.bottomMargin = dp(4);
            root.setLayoutParams(lp);
            return new Row(root);
        }
        @Override public void onBindViewHolder(@NonNull Row holder, int position) { holder.bind(order.get(position)); }
        @Override public int getItemCount() { return order.size(); }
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
        if (busy || failed || order.equals(slots)) return;
        busy = true;
        updateSave();
        final ArrayList<Integer> ids = new ArrayList<>();
        for (Slot slot : slots) ids.add(slot.id);
        final org.telegram.tgnet.TLObject request;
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
            busy = false;
            dismiss();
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
                        controller.processUpdates((TLGen_Updates) response, false);
                        done.complete(true, true);
                    } else if (error != null && "MESSAGE_NOT_MODIFIED".equals(error.text)) {
                        done.complete(true, false);
                    } else {
                        done.complete(false, false);
                    }
                }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private void finishFailure(int resId) {
        busy = false;
        failed = true;
        status.setText(getString(resId));
        updateSave();
    }
}
