package org.telegram.ui;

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
    private int request, previewRequest, workingReportRequest;
    private boolean inspectingWorkingCopies;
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

        Row(int type, String text, String value, Runnable action) {
            this(type, text, value, action, 0);
        }

        Row(int type, String text, String value, Runnable action, int icon) {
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

    private static String bytes(long value) {
        return value < 0 ? tr("Недоступно", "Unavailable") : OriGramSettingsStrings.formatFileSize(value);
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
        workingReportRequest++;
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
        OriGramDraftInventory.load(currentAccount, snapshot -> {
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
            header(tr("Текущий аккаунт", "Current account"));
            value(tr("Всего черновиков", "Total drafts"), Integer.toString(snapshot.items.size()), null);
            value(tr("Локальная база OriGram", "OriGram local database"), Integer.toString(snapshot.savedCount), null);
            int liveCount = 0, nativeCount = 0;
            for (OriGramDraftInventory.Item item : snapshot.items) {
                if (item.isNative()) nativeCount++;
                else if (!item.persisted || item.state != OriGramDraftInventory.State.SAVED) liveCount++;
            }
            if (nativeCount > 0) value(tr("Штатные черновики Telegram", "Telegram drafts"), Integer.toString(nativeCount), null);
            if (liveCount > 0) {
                value(tr("В памяти или в работе", "In memory or in progress"), Integer.toString(liveCount), null);
            }
            value(tr("Данные OriGram", "OriGram data"), bytes(snapshot.payloadBytes), null);
            value(tr("Копии вложений", "Attachment copies"),
                    (snapshot.assetBytesComplete ? "" : "≥ ") + bytes(snapshot.assetBytes), null);
            if (!snapshot.assetBytesComplete) {
                info(tr("Часть файлов недоступна, размер указан не полностью.",
                        "Some files are unavailable; the size is incomplete."));
            }
            header(tr("На устройстве", "On this device"));
            value(tr("Рабочие копии всех аккаунтов", "Working copies, all accounts"),
                    bytes(snapshot.deviceWorkingBytes), null);
            info(tr("Рабочие файлы могут использоваться отправкой. Это не объём, который можно гарантированно освободить. Оригиналы медиа и служебные расходы SQLite не учитываются.",
                    "Working files may be used by sends. This is not guaranteed reclaimable space. Original media and SQLite overhead are excluded."));
            value(tr("Проверить рабочие копии", "Inspect working copies"), "", this::inspectWorkingCopies);
            value(tr("Обновить список", "Refresh list"), "", this::reload);
            if (snapshot.items.isEmpty()) {
                info(tr("Нет черновиков.", "No drafts."));
            } else {
                ArrayList<OriGramDraftInventory.Item> deletable = new ArrayList<>();
                for (OriGramDraftInventory.Item item : snapshot.items) {
                    if (item.canDelete()) deletable.add(item);
                }
                if (!deletable.isEmpty()) {
                    value(tr("Удалить сохранённые черновики", "Delete saved drafts"),
                            Integer.toString(deletable.size()), () -> confirmDelete(deletable));
                }
                header(tr("Черновики", "Drafts"));
                appendDraftRows(snapshot.items);
            }
            info(tr("Размеры относятся только к сохранённым данным OriGram. Текст и голосовые черновики Telegram показаны без копирования и управляются в штатном редакторе. Секретные чаты, новые открытые пикеры и кандидаты на замену не включены.",
                    "Sizes cover only saved OriGram data. Telegram text and voice drafts are shown without copying and managed in the native composer. Secret chats, new open pickers and pending replacements are excluded."));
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
            String status = item.state == OriGramDraftInventory.State.SAVED ? "" : " · " + stateLabel(item.state);
            String count = item.isNative() || item.kind == OriGramDraftInventory.EDIT
                    ? "" : Integer.toString(item.count);
            rows.add(new Row(VALUE, name + status, count,
                    () -> { if (!loading && !deleting) {
                        if (item.canPreview()) openPreview(item);
                        else showDetails(item);
                    } }, OriGramDraftPresentation.icon(item.kind)));
        }
    }

    private void inspectWorkingCopies() {
        if (destroyed || loading || deleting || inspectingWorkingCopies || getParentActivity() == null) return;
        inspectingWorkingCopies = true;
        final int token = ++workingReportRequest;
        OriGramDraftInventory.inspectWorkingCopies(report -> {
            if (destroyed || workingReportRequest != token) return;
            inspectingWorkingCopies = false;
            if (getParentActivity() == null || loading || deleting) return;
            String message;
            if (report == null) {
                message = tr("Не удалось прочитать рабочий каталог.", "Could not read the working directory.");
            } else {
                StringBuilder details = new StringBuilder();
                if (report.referencesAvailable) {
                    details.append(tr("Найдены ссылки или сеансовая защита: ", "Referenced or session-protected: "))
                            .append(report.referencedCount).append(" · ").append(bytes(report.referencedBytes));
                } else {
                    details.append(tr("Не удалось проверить ссылки всех аккаунтов.", "Could not check references for all accounts."));
                }
                details.append("\n\n").append(tr("Переданные копии без подтверждённых ссылок: ", "Handed-off copies without confirmed references: "))
                        .append(report.unverifiedCount).append(" · ").append(bytes(report.unverifiedBytes));
                details.append("\n\n").append(tr("Незавершённые и не переданные: ", "Incomplete and unclaimed: "))
                        .append(report.unclaimedCount).append(" · ").append(bytes(report.unclaimedBytes));
                details.append("\n\n").append(tr("Отсутствие найденной ссылки не доказывает, что файл больше не нужен. Эта проверка ничего не удаляет.",
                        "An absent reference does not prove a file is no longer needed. This check deletes nothing."));
                message = details.toString();
            }
            AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
            builder.setTitle(tr("Рабочие копии", "Working copies"));
            builder.setMessage(message);
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
            showDialog(builder.create());
        });
    }

    private static String oneLine(String text) {
        String line = text.replace('\n', ' ').replace('\r', ' ').trim();
        return line.length() > 80 ? line.substring(0, 80) + "…" : line;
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
                TLRPC.User user = getMessagesController().getUser(dialog);
                if (user != null) name = UserObject.getUserName(user);
            } else if (DialogObject.isChatDialog(dialog)) {
                TLRPC.Chat chat = getMessagesController().getChat(-dialog);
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
        String message = chatLabel(item.chatKey)
                + "\n" + tr("Состояние: ", "Status: ") + stateLabel(item.state);
        if (!item.isNative()) {
            message += "\n" + tr("Элементов: ", "Items: ") + item.count
                    + "\n" + tr("Данные: ", "Data: ") + bytes(item.payloadBytes)
                    + "\n" + tr("Копии файлов: ", "File copies: ") + bytes(item.assetBytes);
        } else if (!item.canPreview()) {
            message += "\n\n" + tr("Старая голосовая запись не содержит идентификатор чата. Откройте её в исходном чате.",
                    "This older voice record has no chat identifier. Open it in its original chat.");
        } else {
            message += "\n\n" + tr("Управляется в штатном редакторе Telegram.", "Managed in Telegram's native composer.");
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
        } else if (item.isNative() && item.canPreview()) {
            builder.setNegativeButton(tr("Открыть чат", "Open chat"), (dialog, which) -> openNativeChat(item));
        }
        showDialog(builder.create());
    }

    private void openNativeChat(OriGramDraftInventory.Item item) {
        long[] target = OriGramDraftInventory.nativeTarget(currentAccount, item);
        if (target == null) { reload(); return; }
        long did = target[0], thread = target[1];
        Bundle args = new Bundle();
        if (DialogObject.isUserDialog(did)) args.putLong("user_id", did);
        else if (DialogObject.isChatDialog(did)) args.putLong("chat_id", -did);
        else return;
        if (!getMessagesController().checkCanOpenChat(args, this)) return;
        ChatActivity chat = null;
        if (thread == 0) {
            TLRPC.Chat group = did < 0 ? getMessagesController().getChat(-did) : null;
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
        presentFragment(chat);
    }

    private void openPreview(OriGramDraftInventory.Item item) {
        if (destroyed || loading || deleting || getParentActivity() == null) return;
        final int token = ++previewRequest;
        OriGramDraftInventory.loadPreview(currentAccount, item, preview -> {
            if (destroyed || token != previewRequest || loading || deleting || getParentActivity() == null) return;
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
        builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        if (item.canDelete()) {
            builder.setNegativeButton(LocaleController.getString(R.string.Delete),
                    (dialog, which) -> confirmDelete(java.util.Collections.singletonList(item)));
        }
        if (item.isNative() && item.canPreview()) {
            builder.setNegativeButton(tr("Открыть чат", "Open chat"), (dialog, which) -> openNativeChat(item));
        }
        builder.setNeutralButton(tr("Сведения", "Details"), (dialog, which) -> showDetails(item));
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
