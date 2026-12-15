package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.Forum.ForumUtilities;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

/** Local-only header switcher. One snapshot of the active folder or forum; no requests. */
public final class OriGramQuickChatPanel extends LinearLayout {
    public static final class Entry {
        final long id;
        final TLObject peer;
        final TLRPC.TL_forumTopic topic;
        final String title, searchTitle;
        final int unread, recentRank;
        final boolean marked;

        public Entry(long id, TLObject peer, TLRPC.TL_forumTopic topic, String title,
                     int unread, boolean marked, int recentRank) {
            this.id = id;
            this.peer = peer;
            this.topic = topic;
            this.title = title == null ? "" : title;
            this.searchTitle = this.title.toLowerCase(Locale.ROOT);
            this.unread = unread;
            this.marked = marked;
            this.recentRank = recentRank;
        }
    }

    private final Theme.ResourcesProvider provider;
    private final int account;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
    private final ArrayList<Entry> entries;
    private final ArrayList<Entry> visible = new ArrayList<>();
    private final Consumer<Long> onSelected;
    private final OriGramToggleButton[] tabs = new OriGramToggleButton[3];
    private final EditText search;
    private final RecyclerView list;
    private final TextView empty;
    private int mode;
    private Row hovered;
    private final int[] hoverLocation = new int[2];

    public OriGramQuickChatPanel(Context context, Theme.ResourcesProvider provider, int account,
                                ArrayList<Entry> entries, boolean topics, int listHeight,
                                Consumer<Long> onSelected) {
        super(context);
        this.provider = provider;
        this.account = account;
        this.entries = entries;
        this.onSelected = onSelected;
        setOrientation(VERTICAL);
        setPadding(dp(6), dp(6), dp(6), dp(6));
        setFocusableInTouchMode(true);

        LinearLayout filters = new LinearLayout(context);
        String[] names = {topics ? tr("Темы", "Topics") : tr("Папка", "Folder"),
                tr("Недавние", "Recent"), tr("Непрочит.", "Unread")};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            OriGramToggleButton button = tabs[i] = new OriGramToggleButton(context, provider, names[i]);
            button.setTextSize(12);
            button.setMaxLines(1);
            button.setMinHeight(dp(36));
            button.setPadding(dp(2), dp(4), dp(2), dp(4));
            button.setOnClickListener(v -> {
                mode = index;
                refresh();
            });
            LayoutParams lp = new LayoutParams(0, dp(36), 1f);
            if (i > 0) lp.leftMargin = dp(4);
            filters.addView(button, lp);
        }
        addView(filters, new LayoutParams(-1, -2));

        search = new EditText(context);
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setHint(tr("Поиск по названию", "Search by name"));
        search.setTextColor(color(Theme.key_dialogTextBlack));
        search.setHintTextColor(color(Theme.key_dialogTextGray2));
        search.setBackground(Theme.createRoundRectDrawable(dp(16), color(Theme.key_windowBackgroundWhite)));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            hideKeyboard();
            return true;
        });
        LayoutParams searchParams = new LayoutParams(-1, dp(40));
        searchParams.topMargin = dp(6);
        addView(search, searchParams);

        FrameLayout results = new FrameLayout(context);
        LayoutParams resultParams = new LayoutParams(-1, listHeight);
        resultParams.topMargin = dp(4);
        addView(results, resultParams);
        list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setItemAnimator(null);
        list.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return visible.size(); }
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                return new RecyclerView.ViewHolder(new Row(context)) {};
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                ((Row) holder.itemView).bind(visible.get(position));
            }
        });
        results.addView(list, new FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(context);
        empty.setTextSize(14);
        empty.setGravity(Gravity.CENTER);
        empty.setTextColor(color(Theme.key_dialogTextGray2));
        results.addView(empty, new FrameLayout.LayoutParams(-1, -1));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        refresh();
        requestFocus();
    }

    public void setListHeight(int height) {
        View container = (View) list.getParent();
        ViewGroup.LayoutParams lp = container.getLayoutParams();
        if (lp.height != height) {
            lp.height = height;
            container.setLayoutParams(lp);
        }
    }

    /** Raw hit testing within the actually visible area of the overlay. */
    public long hoverAt(float rawX, float rawY, boolean inside) {
        Row next = null;
        if (inside) {
            list.getLocationOnScreen(hoverLocation);
            float x = rawX - hoverLocation[0], y = rawY - hoverLocation[1];
            if (x >= 0 && x < list.getWidth() && y >= 0 && y < list.getHeight()) {
                View child = list.findChildViewUnder(x, y);
                if (child instanceof Row) next = (Row) child;
            }
        }
        if (hovered != next) {
            if (hovered != null) hovered.setPressed(false);
            hovered = next;
            if (hovered != null) hovered.setPressed(true);
        }
        return hovered == null ? 0 : hovered.entryId;
    }

    public void hideKeyboard() {
        if (search.hasFocus()) AndroidUtilities.hideKeyboard(search);
        search.clearFocus();
        requestFocus();
    }

    private String tr(String ru, String en) { return russian ? ru : en; }
    private int color(int key) { return Theme.getColor(key, provider); }

    private void refresh() {
        for (int i = 0; i < tabs.length; i++) tabs[i].setChecked(i == mode);
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        hoverAt(0, 0, false);
        visible.clear();
        for (Entry entry : entries) {
            if (mode == 1 && entry.recentRank < 0 || mode == 2 && entry.unread <= 0 && !entry.marked) continue;
            if (!query.isEmpty() && !entry.searchTitle.contains(query)) continue;
            visible.add(entry);
        }
        if (mode == 1) visible.sort((a, b) -> Integer.compare(a.recentRank, b.recentRank));
        list.getAdapter().notifyDataSetChanged();
        list.scrollToPosition(0);
        empty.setVisibility(visible.isEmpty() ? VISIBLE : GONE);
        empty.setText(query.isEmpty() ? tr("Здесь пока пусто", "Nothing here yet") : tr("Ничего не найдено", "No results"));
    }

    private final class Row extends LinearLayout {
        final BackupImageView avatar;
        final AvatarDrawable placeholder = new AvatarDrawable();
        final TextView title, subtitle, counter;
        long entryId;

        Row(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(8), dp(4), dp(8), dp(4));
            setLayoutParams(new RecyclerView.LayoutParams(-1, dp(52)));
            setBackground(Theme.createRadSelectorDrawable(color(Theme.key_listSelector), 12, 12));
            avatar = new BackupImageView(context);
            avatar.getImageReceiver().setCurrentAccount(account);
            addView(avatar, new LayoutParams(dp(36), dp(36)));
            LinearLayout labels = new LinearLayout(context);
            labels.setOrientation(VERTICAL);
            labels.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams textParams = new LayoutParams(0, -1, 1f);
            textParams.leftMargin = dp(8);
            addView(labels, textParams);
            title = new TextView(context);
            title.setTextSize(15);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(color(Theme.key_dialogTextBlack));
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(title, new LayoutParams(-1, -2));
            subtitle = new TextView(context);
            subtitle.setTextSize(12);
            subtitle.setTextColor(color(Theme.key_dialogTextGray2));
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(subtitle, new LayoutParams(-1, -2));
            counter = new TextView(context);
            counter.setTextSize(12);
            counter.setGravity(Gravity.CENTER);
            counter.setSingleLine(true);
            counter.setMinWidth(dp(22));
            counter.setPadding(dp(6), 0, dp(6), 0);
            counter.setTextColor(color(Theme.key_chats_unreadCounterText));
            counter.setBackground(Theme.createRoundRectDrawable(dp(11), color(Theme.key_chats_unreadCounter)));
            LayoutParams counterParams = new LayoutParams(-2, dp(22));
            counterParams.leftMargin = dp(6);
            addView(counter, counterParams);
        }

        void bind(Entry entry) {
            entryId = entry.id;
            title.setText(entry.title);
            avatar.getImageReceiver().clearImage();
            avatar.setRoundRadius(dp(18));
            CharSequence status = "";
            if (entry.topic != null) {
                ForumUtilities.setTopicIcon(getContext(), avatar.getImageReceiver(), entry.topic, true, true, provider);
                if (entry.peer instanceof TLRPC.Chat) status = ((TLRPC.Chat) entry.peer).title;
            } else if (entry.peer instanceof TLRPC.User) {
                TLRPC.User user = (TLRPC.User) entry.peer;
                placeholder.setInfo(account, user);
                if (UserObject.isUserSelf(user)) {
                    placeholder.setAvatarType(AvatarDrawable.AVATAR_TYPE_SAVED);
                    avatar.getImageReceiver().setImageBitmap(placeholder);
                    status = LocaleController.getString(R.string.ChatYourSelf);
                } else {
                    avatar.setForUserOrChat(user, placeholder);
                    status = user.bot ? UserObject.getBotStatus(user) : LocaleController.formatUserStatus(account, user, new boolean[1], null);
                }
            } else if (entry.peer instanceof TLRPC.Chat) {
                TLRPC.Chat chat = (TLRPC.Chat) entry.peer;
                placeholder.setInfo(account, chat);
                avatar.setRoundRadius(dp(ChatObject.isForum(chat) ? 13 : 18));
                avatar.setForUserOrChat(chat, placeholder);
                status = chat.participants_count > 0 ? LocaleController.formatPluralString(
                        ChatObject.isChannelAndNotMegaGroup(chat) ? "Subscribers" : "Members", chat.participants_count)
                        : ChatAvatarContainer.getChatSubtitle(chat, null, 0);
            }
            subtitle.setText(status);
            subtitle.setVisibility(TextUtils.isEmpty(status) ? GONE : VISIBLE);
            counter.setVisibility(entry.unread > 0 || entry.marked ? VISIBLE : GONE);
            counter.setText(entry.unread > 999 ? "999+" : entry.unread > 0 ? String.valueOf(entry.unread) : "•");
            setOnClickListener(v -> {
                hideKeyboard();
                onSelected.accept(entry.id);
            });
        }
    }
}
