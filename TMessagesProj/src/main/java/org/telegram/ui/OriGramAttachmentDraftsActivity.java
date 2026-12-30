package org.telegram.ui;

import org.telegram.tlgen.*;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.Components.Forum.ForumUtilities;
import android.os.Bundle;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramDraftInventory;
import org.telegram.ui.Components.OriGramDraftPresentation;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Unified overview; Telegram owns text/voice state and OriGram owns attachment/edit state. */
public final class OriGramAttachmentDraftsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {
    private static final int HEADER = 0, VALUE = 1, INFO = 2;
    private final ArrayList<Row> rows = new ArrayList<>();
    private RecyclerListView list;
    private Adapter adapter;
    private int request, previewRequest;
    private boolean destroyed, loading, deleting, foreground, nativeRefreshPending, localRefreshPending;
    private OriGramDraftInventory.Snapshot lastSnapshot;
    private long snapshotOwner;
    private final Runnable nativeRefresh = () -> {
        if (destroyed || !foreground || deleting || loading) return;
        boolean full = localRefreshPending || lastSnapshot == null;
        nativeRefreshPending = false;
        localRefreshPending = false;
        if (full) {
            reload();
            return;
        }
        OriGramDraftInventory.Snapshot updated = OriGramDraftInventory.refreshNative(currentAccount, snapshotOwner, lastSnapshot);
        if (updated == null) {
            reload();
        } else if (updated != lastSnapshot) {
            lastSnapshot = updated;
            render(updated);
        }
    };
    private String deletionNotice;
    private boolean searching;
    private String searchQuery = "";

    private static class Row {
        final int type;
        final String text, value;
        final Runnable action;
        final int icon;
        final OriGramDraftInventory.Item draft;

        Row(int type, String text, String value, Runnable action) {
            this(type, text, value, action, 0);
        }

        Row(int type, String text, String value, Runnable action, int icon) {
            this(type, text, value, action, icon, null);
        }

        Row(int type, String text, String value, Runnable action, int icon, OriGramDraftInventory.Item draft) {
            this.draft = draft;
            this.icon = icon;
            this.type = type;
            this.text = text;
            this.value = value;
            this.action = action;
        }
    }

    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    static String title() {
        return tr("Черновики", "Drafts");
    }

    @Override protected boolean useSimpleActionBar() { return true; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return list; }

    @Override public boolean onFragmentCreate() {
        if (!super.onFragmentCreate()) return false;
        getNotificationCenter().addObserver(this, NotificationCenter.oriGramDraftInventoryChanged);
        getMediaDataController().loadDraftsIfNeed();
        return true;
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (destroyed || account != currentAccount || id != NotificationCenter.oriGramDraftInventoryChanged) return;
        if (args.length > 0 && Boolean.TRUE.equals(args[0])) localRefreshPending = true;
        else nativeRefreshPending = true;
        if (!foreground || loading || deleting) return;
        AndroidUtilities.cancelRunOnUIThread(nativeRefresh);
        AndroidUtilities.runOnUIThread(nativeRefresh, 250);
    }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(title());
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) finishFragment();
            }
        });
        simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override public void onSearchExpand() {
                        searching = true;
                        refreshSearchRows();
                    }

                    @Override public void onSearchCollapse() {
                        searching = false;
                        searchQuery = "";
                        refreshSearchRows();
                    }

                    @Override public void onTextChanged(EditText editText) {
                        searchQuery = editText.getText().toString();
                        if (searching) refreshSearchRows();
                    }
                }).setSearchFieldHint(LocaleController.getString(R.string.Search));
        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        list = new RecyclerListView(context);
        list.setSections();
        list.setSectionsDrawBackground(true);
        list.setVerticalScrollBarEnabled(false);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter = new Adapter(context));
        list.setOnItemClickListener((v, position) -> {
            if (position >= 0 && position < rows.size()) {
                Runnable action = rows.get(position).action;
                if (action != null) action.run();
            }
        });
        list.setOnItemLongClickListener((v, position) -> {
            if (position < 0 || position >= rows.size()) return false;
            OriGramDraftInventory.Item item = rows.get(position).draft;
            if (!currentItem(item)) return false;
            showDraftPreviewOrDetails(item);
            return true;
        });
        root.addView(list, LayoutHelper.createFrame(-1, -1));
        reload();
        return root;
    }

    @Override public void onResume() {
        super.onResume();
        foreground = true;
        if (adapter != null && !loading) reload();
    }

    @Override public void onPause() {
        foreground = false;
        previewRequest++;
        AndroidUtilities.cancelRunOnUIThread(nativeRefresh);
        super.onPause();
    }

    @Override public void onFragmentDestroy() {
        destroyed = true;
        getNotificationCenter().removeObserver(this, NotificationCenter.oriGramDraftInventoryChanged);
        lastSnapshot = null;
        AndroidUtilities.cancelRunOnUIThread(nativeRefresh);
        request++;
        previewRequest++;
        super.onFragmentDestroy();
    }

    private void header(String text) { rows.add(new Row(HEADER, text, null, null)); }
    private void info(String text) { rows.add(new Row(INFO, text, null, null)); }
    private void value(String text, String value, Runnable action) {
        rows.add(new Row(VALUE, text, value, action));
    }

    private void reload() {
        if (destroyed || loading || deleting || adapter == null) return;
        loading = true;
        nativeRefreshPending = localRefreshPending = false;
        AndroidUtilities.cancelRunOnUIThread(nativeRefresh);
        previewRequest++;
        final int token = ++request;
        final long owner = getUserConfig().getClientUserId();
        if (rows.isEmpty()) {
            info(tr("Загрузка черновиков…", "Loading drafts…"));
            adapter.notifyDataSetChanged();
        }
        OriGramDraftInventory.loadOverview(currentAccount, snapshot -> {
            if (destroyed || request != token || adapter == null) return;
            loading = false;
            if (owner != getUserConfig().getClientUserId()) {
                lastSnapshot = null;
                snapshotOwner = 0;
                rows.clear();
                reload();
                return;
            }
            snapshotOwner = owner;
            lastSnapshot = snapshot;
            render(snapshot);
            if (foreground && (nativeRefreshPending || localRefreshPending)) {
                AndroidUtilities.runOnUIThread(nativeRefresh, 250);
            }
        });
    }

    private void refreshSearchRows() {
        if (destroyed || adapter == null || loading || deleting) return;
        if (lastSnapshot != null && snapshotOwner != getUserConfig().getClientUserId()) {
            lastSnapshot = null;
            rows.clear();
            reload();
            return;
        }
        // A pending preview belongs to the old list/query, not to the new results.
        previewRequest++;
        render(lastSnapshot);
        if (list != null) list.scrollToPosition(0);
    }

    private List<OriGramDraftInventory.Item> searchItems(OriGramDraftInventory.Snapshot snapshot) {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return snapshot.items;
        String[] terms = query.split("\\s+");
        ArrayList<OriGramDraftInventory.Item> matches = new ArrayList<>();
        String lastKey = null, chat = "";
        for (OriGramDraftInventory.Item item : snapshot.items) {
            if (!item.chatKey.equals(lastKey)) {
                lastKey = item.chatKey;
                chat = chatLabel(lastKey);
            }
            String text = (chat + " " + kindLabel(item.kind) + " " + stateLabel(item.state)
                    + " " + (item.title == null ? "" : item.title)).toLowerCase(Locale.ROOT);
            boolean match = true;
            for (String term : terms) {
                if (!text.contains(term)) {
                    match = false;
                    break;
                }
            }
            if (match) matches.add(item);
        }
        return matches;
    }

    private void render(OriGramDraftInventory.Snapshot snapshot) {
        rows.clear();
        if (deletionNotice != null) {
            info(deletionNotice);
            deletionNotice = null;
        }
        if (snapshot == null) {
            info(tr("Не удалось прочитать хранилище черновиков.", "Could not read draft storage."));
            value(tr("Повторить", "Retry"), "", this::reload);
        } else if (searching) {
            List<OriGramDraftInventory.Item> matches = searchItems(snapshot);
            header(tr("Найдено: ", "Found: ") + matches.size());
            if (matches.isEmpty()) {
                info(searchQuery.trim().isEmpty() ? tr("Нет черновиков.", "No drafts.")
                        : tr("Ничего не найдено.", "No results."));
            } else {
                appendDraftRows(matches);
            }
        } else {
            if (snapshot.items.isEmpty()) {
                info(tr("Нет черновиков.", "No drafts."));
            } else {
                header(tr("Черновики · ", "Drafts · ") + snapshot.items.size());
                appendDraftRows(snapshot.items);
                ArrayList<OriGramDraftInventory.Item> deletable = new ArrayList<>();
                for (OriGramDraftInventory.Item item : snapshot.items) {
                    if (item.canDelete()) deletable.add(item);
                }
                if (!deletable.isEmpty()) {
                    header(tr("Управление", "Manage"));
                    value(tr("Удалить сохранённые черновики OriGram", "Delete saved OriGram drafts"),
                            Integer.toString(deletable.size()), () -> confirmDelete(deletable));
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void appendDraftRows(List<OriGramDraftInventory.Item> items) {
        String lastKey = null;
        for (OriGramDraftInventory.Item item : items) {
            if (!item.chatKey.equals(lastKey)) {
                lastKey = item.chatKey;
                header(chatLabel(lastKey));
            }
            String name = kindLabel(item.kind);
            if (item.title != null && !item.title.trim().isEmpty()) {
                name += " · " + oneLine(item.title);
            }
            String status = item.state == OriGramDraftInventory.State.SAVED || item.isNative() ? "" : " · " + stateLabel(item.state);
            String count = item.isNative() || item.kind == OriGramDraftInventory.EDIT
                    ? "" : Integer.toString(item.count);
            rows.add(new Row(VALUE, name + status, count,
                    () -> openDraftRow(item), OriGramDraftPresentation.icon(item.kind), item));
        }
    }

    private static String oneLine(String text) {
        return OriGramDraftPresentation.oneLine(text, 80);
    }

    private String chatLabel(String key) {
        try {
            String[] parts = key.split(":", -1);
            if (parts.length != 5) throw new IllegalArgumentException();
            long dialog = Long.parseLong(parts[2]);
            if ("voice".equals(parts[3])) return tr("Голосовой черновик · чат неизвестен", "Voice draft · unknown chat");
            boolean edit = "edit".equals(parts[3]);
            long thread = edit ? 0 : Long.parseLong(parts[3]);
            int mode = edit ? 0 : Integer.parseInt(parts[4]);
            String name = null;
            if (DialogObject.isUserDialog(dialog)) {
                TLGen_User user = getMessagesController().getUser(dialog);
                if (user != null) name = UserObject.getUserName(user);
            } else if (DialogObject.isChatDialog(dialog)) {
                TLGen_Chat chat = getMessagesController().getChat(-dialog);
                if (chat != null) name = chat.title;
            }
            if (name == null || name.trim().isEmpty()) name = tr("Чат ", "Chat ") + dialog;
            if (edit) name += " · " + tr("Сообщение ", "Message ") + parts[4];
            if (thread != 0) {
                TLRPC.TL_forumTopic topic = DialogObject.isChatDialog(dialog)
                        ? getMessagesController().getTopicsController().findTopic(-dialog, thread) : null;
                name += " · " + (topic != null && topic.title != null && !topic.title.isEmpty()
                        ? topic.title : tr("Тема ", "Topic ") + thread);
            }
            if (mode != 0) name += " · " + tr("Режим ", "Mode ") + mode;
            return oneLine(name);
        } catch (RuntimeException error) {
            return tr("Неизвестный чат", "Unknown chat");
        }
    }

    private static String kindLabel(int kind) {
        return OriGramDraftPresentation.label(kind);
    }

    private static String stateLabel(OriGramDraftInventory.State state) {
        switch (state) {
            case MEMORY: return tr("В памяти", "In memory");
            case SAVING: return tr("Сохраняется", "Saving");
            case EDITING: return tr("Редактируется", "Editing");
            case BUSY: return tr("Занят", "Busy");
            case NATIVE: return tr("Telegram", "Telegram");
            default: return tr("Сохранён", "Saved");
        }
    }

    private void showDetails(OriGramDraftInventory.Item item) {
        if (getParentActivity() == null) return;
        String message = chatLabel(item.chatKey);
        if (!item.isNative()) {
            if (item.state != OriGramDraftInventory.State.SAVED)
                message += "\n" + stateLabel(item.state);
            if (item.kind != OriGramDraftInventory.EDIT)
                message += "\n" + tr("Элементов: ", "Items: ") + item.count;
        } else if (!item.canPreview()) {
            message += "\n\n" + tr("Откройте голосовой черновик в исходном чате.",
                    "Open the voice draft in its original chat.");
        }
        if (item.title != null && !item.title.trim().isEmpty()) message += "\n\n" + oneLine(item.title);
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle(kindLabel(item.kind));
        builder.setMessage(message);
        if (item.canPreview()) {
            builder.setPositiveButton(tr("Предпросмотр", "Preview"), (dialog, which) -> openPreview(item));
        } else {
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        }
        if (item.canDelete()) {
            builder.setNegativeButton(LocaleController.getString(R.string.Delete),
                    (dialog, which) -> confirmDelete(java.util.Collections.singletonList(item)));
        }
        if (sourceTarget(item) != null) {
            builder.setNeutralButton(tr("Открыть чат", "Open chat"), (dialog, which) -> openSourceChat(item));
        }
        showDialog(builder.create());
    }

    private boolean currentItem(OriGramDraftInventory.Item item) {
        return item != null && !destroyed && !loading && !deleting && lastSnapshot != null
                && snapshotOwner > 0 && snapshotOwner == getUserConfig().getClientUserId()
                && lastSnapshot.items.contains(item);
    }

    private long[] sourceTarget(OriGramDraftInventory.Item item) {
        return currentItem(item) ? OriGramDraftInventory.sourceTarget(currentAccount, item) : null;
    }

    private void showDraftPreviewOrDetails(OriGramDraftInventory.Item item) {
        if (!currentItem(item)) return;
        if (item.canPreview()) openPreview(item);
        else showDetails(item);
    }

    private void openDraftRow(OriGramDraftInventory.Item item) {
        if (!currentItem(item)) return;
        if (item.isNative() && item.canPreview()) {
            long[] target = sourceTarget(item);
            if (target == null) {
                // A native draft can have changed since the last projection.
                reload();
                return;
            }
            if (canNavigateToSource(target)) {
                openSourceChat(item);
                return;
            }
        }
        showDraftPreviewOrDetails(item);
    }

    private boolean canNavigateToSource(long[] target) {
        if (target == null) return false;
        long did = target[0], thread = target[1];
        if (DialogObject.isUserDialog(did)) return thread == 0;
        if (!DialogObject.isChatDialog(did) || did == Long.MIN_VALUE) return false;
        TLGen_Chat group = getMessagesController().getChat(-did);
        if (group == null || ChatObject.isMonoForum(group)) return false;
        if (thread == 0) return !ChatObject.isForum(group);
        return thread > 0 && thread <= Integer.MAX_VALUE && ChatObject.isForum(group)
                && getMessagesController().getTopicsController().findTopic(-did, (int) thread) != null;
    }

    private boolean canContinueAttachment(OriGramDraftInventory.Item item) {
        return !item.isNative() && item.kind != OriGramDraftInventory.EDIT
                && item.canDelete() && canNavigateToSource(sourceTarget(item));
    }

    private void openSourceChat(OriGramDraftInventory.Item item) {
        openSourceChat(item, false);
    }

    private void openSourceChat(OriGramDraftInventory.Item item, boolean continueAttachment) {
        if (getParentActivity() == null) return;
        long[] target = sourceTarget(item);
        if (target == null) { reload(); return; }
        long did = target[0], thread = target[1];
        Bundle args = new Bundle();
        if (DialogObject.isUserDialog(did)) args.putLong("user_id", did);
        else if (DialogObject.isChatDialog(did)) args.putLong("chat_id", -did);
        else return;
        if (!getMessagesController().checkCanOpenChat(args, this)) return;
        ChatActivity chat = null;
        if (thread == 0) {
            TLGen_Chat group = did < 0 ? getMessagesController().getChat(-did) : null;
            if (!ChatObject.isForum(group) && !ChatObject.isMonoForum(group)) chat = new ChatActivity(args);
        } else if (did < 0 && thread > 0 && thread <= Integer.MAX_VALUE) {
            TLRPC.TL_forumTopic topic = getMessagesController().getTopicsController().findTopic(-did, (int) thread);
            if (topic != null) chat = ForumUtilities.getChatActivityForTopic(this, -did, topic, 0, args);
        }
        if (chat == null) {
            AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
            builder.setMessage(tr("Откройте исходную тему или чат вручную.", "Open the original topic or chat manually."));
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
            showDialog(builder.create());
            return;
        }
        chat.setCurrentAccount(currentAccount);
        if (continueAttachment && canContinueAttachment(item)) {
            chat.requestOriGramAttachmentDraftContinuation(item.chatKey, item.id, item.kind);
        }
        previewRequest++;
        if (simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                && simpleActionBar.getSearchField() != null) {
            AndroidUtilities.hideKeyboard(simpleActionBar.getSearchField());
        }
        presentFragment(chat);
    }

    private void openPreview(OriGramDraftInventory.Item item) {
        if (!currentItem(item) || !foreground || getParentActivity() == null) return;
        final int token = ++previewRequest;
        OriGramDraftInventory.loadPreview(currentAccount, item, preview -> {
            if (!currentItem(item) || !foreground || token != previewRequest || getParentActivity() == null) return;
            if (preview == null) {
                AlertDialog.Builder failure = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
                failure.setTitle(tr("Предпросмотр недоступен", "Preview unavailable"));
                failure.setMessage(tr("Черновик занят, удалён или сохранён в неподдерживаемом формате.",
                        "The draft is busy, deleted or uses an unsupported format."));
                failure.setPositiveButton(LocaleController.getString(R.string.OK), null);
                showDialog(failure.create());
                return;
            }
            showPreview(item, preview);
        });
    }

    private void showPreview(OriGramDraftInventory.Item item, OriGramDraftInventory.Preview preview) {
        final Context context = getParentActivity();
        if (context == null) return;
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setFillViewport(false);
        android.widget.LinearLayout content = new android.widget.LinearLayout(context);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(12));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        if (preview.sourcesUnavailable) {
            addPreviewText(content, tr("Исходные данные недоступны. Черновик сохранён.",
                    "Some source data is unavailable. The draft is unchanged."));
        }
        for (OriGramDraftInventory.PreviewLine line : preview.lines) {
            if (item.kind == OriGramDraftInventory.GALLERY) {
                android.widget.LinearLayout row = new android.widget.LinearLayout(context);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(4), 0, dp(4));
                if (line.thumbnail != null && !line.spoiler) {
                    org.telegram.ui.Components.BackupImageView image = new org.telegram.ui.Components.BackupImageView(context);
                    image.setRoundRadius(dp(10));
                    image.setImage(line.thumbnail, "72_72", (android.graphics.drawable.Drawable) null);
                    row.addView(image, new android.widget.LinearLayout.LayoutParams(dp(72), dp(72)));
                }
                android.widget.TextView label = previewText(context,
                        (line.spoiler ? tr("Спойлер", "Spoiler") : line.video ? tr("Видео", "Video") : tr("Фото", "Photo"))
                                + (line.text.isEmpty() ? "" : "\n" + line.text));
                label.setPadding(dp(8), 0, 0, 0);
                row.addView(label, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
                content.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
            } else if (line.attachments > 0) {
                addPreviewText(content, tr("Вложения в опросе: ", "Poll attachments: ") + line.attachments);
            } else if (!line.text.isEmpty()) {
                addPreviewText(content, line.text);
            }
        }
        if (preview.omitted > 0) addPreviewText(content, tr("Ещё элементов: ", "More items: ") + preview.omitted);
        if (content.getChildCount() == 0) addPreviewText(content, tr("Нет доступного содержимого.", "No available content."));
        AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider());
        builder.setTitle(kindLabel(item.kind));
        builder.setSubtitle(chatLabel(item.chatKey));
        builder.setView(scroll);
        if (canContinueAttachment(item)) {
            builder.setPositiveButton(tr("Продолжить", "Continue"), (dialog, which) -> openSourceChat(item, true));
        } else if (sourceTarget(item) != null) {
            builder.setPositiveButton(tr("Открыть чат", "Open chat"), (dialog, which) -> openSourceChat(item));
        } else {
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        }
        if (item.canDelete()) {
            builder.setNegativeButton(LocaleController.getString(R.string.Delete),
                    (dialog, which) -> confirmDelete(java.util.Collections.singletonList(item)));
        }
        showDialog(builder.create());
    }

    private static int dp(float value) { return org.telegram.messenger.AndroidUtilities.dp(value); }

    private android.widget.TextView previewText(Context context, String text) {
        android.widget.TextView view = new android.widget.TextView(context);
        view.setTextSize(15);
        view.setTextColor(getThemedColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack));
        view.setText(text);
        return view;
    }

    private void addPreviewText(android.widget.LinearLayout content, String text) {
        android.widget.TextView view = previewText(content.getContext(), text);
        view.setPadding(0, dp(6), 0, dp(6));
        content.addView(view, new android.widget.LinearLayout.LayoutParams(-1, -2));
    }

    private void confirmDelete(java.util.List<OriGramDraftInventory.Item> items) {
        if (getParentActivity() == null || loading || deleting || items.isEmpty()) return;
        final java.util.List<OriGramDraftInventory.Item> selected = new ArrayList<>(items);
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle(tr("Удалить локальные черновики?", "Delete local drafts?"));
        builder.setMessage(tr("Выбрано: ", "Selected: ") + selected.size() + "\n\n"
                + tr("Открытые или занятые черновики будут пропущены. Исходные медиа и отправленные сообщения не удаляются.",
                        "Open or busy drafts will be skipped. Original media and sent messages are not deleted."));
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Delete), (dialog, which) -> deleteSelected(selected));
        AlertDialog confirmation = builder.create();
        showDialog(confirmation);
        android.widget.TextView button = (android.widget.TextView) confirmation.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        if (button != null) org.telegram.ui.ActionBar.ThemeBind.textColor(button,
                org.telegram.ui.ActionBar.Theme.key_text_RedBold);
    }

    private void deleteSelected(java.util.List<OriGramDraftInventory.Item> selected) {
        if (destroyed || loading || deleting) return;
        deleting = true;
        previewRequest++;
        rows.clear();
        info(tr("Удаление черновиков…", "Deleting drafts…"));
        adapter.notifyDataSetChanged();
        OriGramDraftInventory.delete(currentAccount, selected, result -> {
            if (destroyed) return;
            deleting = false;
            deletionNotice = result.success
                    ? tr("Удалено: ", "Deleted: ") + result.removed
                        + ". " + tr("Пропущено: ", "Skipped: ") + result.skipped
                    : tr("Не удалось подтвердить удаление. Обновите список.", "Deletion could not be confirmed. Refresh the list.");
            reload();
        });
    }

    private final class Adapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        Adapter(Context context) { this.context = context; }

        @Override public int getItemCount() { return rows.size(); }
        @Override public int getItemViewType(int position) { return rows.get(position).type; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int p = holder.getAdapterPosition();
            return p >= 0 && p < rows.size() && rows.get(p).action != null;
        }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View view = type == HEADER ? new HeaderCell(context)
                    : type == INFO ? new TextInfoPrivacyCell(context) : new TextSettingsCell(context);
            view.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerListView.Holder(view);
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Row row = rows.get(position);
            if (row.type == HEADER) {
                ((HeaderCell) holder.itemView).setText(row.text);
            } else if (row.type == INFO) {
                ((TextInfoPrivacyCell) holder.itemView).setText(row.text);
            } else {
                boolean divider = position + 1 < rows.size() && rows.get(position + 1).type == VALUE;
                TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                cell.setIcon(row.icon);
                cell.setTextAndValue(row.text, row.value, divider);
            }
        }
    }
}
