package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.OriGramQuickSwipe;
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
        final ArrayList<String> searchUsernames = new ArrayList<>();
        final int unread, mentions, recentRank;
        final boolean marked;

        public Entry(long id, TLObject peer, TLRPC.TL_forumTopic topic, String title,
                     int unread, int mentions, boolean marked, int recentRank) {
            this.id = id;
            this.peer = peer;
            this.topic = topic;
            this.title = title == null ? "" : title;
            this.searchTitle = this.title.toLowerCase(Locale.ROOT);
            // A topic has its own title, not the public address of the parent forum.
            if (topic == null) {
                if (peer instanceof TLGen_User) {
                    TLGen_User user = (TLGen_User) peer;
                    addUsername(user.username);
                    addActiveUsernames(user.usernames);
                } else if (peer instanceof TLGen_Chat) {
                    TLGen_Chat chat = (TLGen_Chat) peer;
                    addUsername(chat.username);
                    addActiveUsernames(chat.usernames);
                }
            }
            this.unread = unread;
            this.mentions = mentions;
            this.marked = marked;
            this.recentRank = recentRank;
        }

        public Entry(long id, TLObject peer, TLRPC.TL_forumTopic topic, String title,
                     int unread, boolean marked, int recentRank) {
            this(id, peer, topic, title, unread, 0, marked, recentRank);
        }

        private void addUsername(String username) {
            if (TextUtils.isEmpty(username)) return;
            String normalized = username.toLowerCase(Locale.ROOT);
            if (!searchUsernames.contains(normalized)) searchUsernames.add(normalized);
        }

        private void addActiveUsernames(java.util.List<TLGen_Username> usernames) {
            if (usernames != null) for (TLGen_Username username : usernames) {
                if (username != null && username.active) addUsername(username.username);
            }
        }

        boolean hasUnread() {
            return OriGramQuickSwipe.matchesUnread(true, unread, mentions, marked);
        }
    }

    private final Theme.ResourcesProvider provider;
    private final int account;
    private final boolean previewOnly;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
    private final ArrayList<Entry> entries;
    private final ArrayList<Entry> visible = new ArrayList<>();
    private final Consumer<Long> onSelected;
    private final TextView[] tabs = new TextView[3];
    private final OriGramPreviewEditor.TabStrip tabStrip;
    private ValueAnimator tabColorAnimator;
    private final EditText search;
    private final ImageView clearSearch;
    private final RecyclerView list;
    private final TextView empty;
    private static final String MODE_PREF = "oriGramQuickChatMode";
    private int mode;
    private OriGramQuickSwipe.PanelQuery query = new OriGramQuickSwipe.PanelQuery("");

    public OriGramQuickChatPanel(Context context, Theme.ResourcesProvider provider, int account,
                                ArrayList<Entry> entries, boolean topics, int listHeight,
                                Consumer<Long> onSelected) {
        this(context, provider, account, entries, topics, listHeight, onSelected, false, false);
    }

    /** Local demonstration: no persisted tab selection or real chat navigation. */
    public OriGramQuickChatPanel(Context context, Theme.ResourcesProvider provider, int account,
                                ArrayList<Entry> entries, boolean topics, int listHeight,
                                Consumer<Long> onSelected, boolean previewOnly, boolean searchOnly) {
        super(context);
        this.provider = provider;
        this.account = account;
        this.previewOnly = previewOnly;
        mode = previewOnly ? 0 : Math.max(0, Math.min(tabs.length - 1,
                MessagesController.getMainSettings(account).getInt(MODE_PREF, 0)));
        this.entries = entries;
        this.onSelected = onSelected;
        setOrientation(VERTICAL);
        setPadding(dp(6), dp(6), dp(6), dp(6));
        setFocusableInTouchMode(true);

        tabStrip = new OriGramPreviewEditor.TabStrip(context,
                () -> color(Theme.key_windowBackgroundGray));
        tabStrip.setBackground(OriGramPreviewEditor.tabSurface(color(Theme.key_windowBackgroundWhite)));
        tabStrip.setClipToOutline(true);
        tabStrip.setTabGestures(this::selectMode);
        String[] names = {topics ? tr("Темы", "Topics") : tr("Папка", "Folder"),
                tr("Недавние", "Recent"), tr("Непрочит.", "Unread")};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            TextView label = tabs[i] = new TextView(context);
            label.setText(names[i]);
            label.setTextSize(12);
            label.setTypeface(AndroidUtilities.bold());
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(dp(2), 0, dp(2), 0);
            label.setFocusable(true);
            label.setOnClickListener(v -> selectMode(index));
            tabStrip.addView(label, new LayoutParams(0, -1, 1f));
        }
        addView(tabStrip, new LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT)));
        if (previewOnly && searchOnly) tabStrip.setVisibility(GONE);
        updateTabSelection(false);

        FrameLayout searchSurface = new FrameLayout(context);
        searchSurface.setBackground(Theme.createRoundRectDrawable(dp(16), color(Theme.key_windowBackgroundWhite)));
        ImageView searchIcon = new ImageView(context);
        searchIcon.setImageResource(R.drawable.msg_search);
        searchIcon.setColorFilter(color(Theme.key_dialogTextGray2));
        searchIcon.setScaleType(ImageView.ScaleType.CENTER);
        searchIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        searchSurface.addView(searchIcon, LayoutHelper.createFrame(36, -1, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        search = new EditText(context);
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setHint(previewOnly && searchOnly ? LocaleController.getString(R.string.Search)
                : topics ? tr("Поиск по названию", "Search by name")
                : OriGramSettingsStrings.ogText("quick_panel_search_username"));
        search.setTextColor(color(Theme.key_dialogTextBlack));
        search.setHintTextColor(color(Theme.key_dialogTextGray2));
        search.setBackground(null);
        search.setPadding(0, 0, 0, 0);
        search.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            hideKeyboard();
            return true;
        });
        searchSurface.addView(search, LayoutHelper.createFrame(-1, -1, Gravity.TOP | Gravity.LEFT, 36, 0, 40, 0));
        clearSearch = new OriGramPressMotion.Image(context);
        clearSearch.setImageResource(R.drawable.ic_close_white);
        clearSearch.setColorFilter(color(Theme.key_dialogTextGray2));
        clearSearch.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        clearSearch.setPadding(dp(10), dp(10), dp(10), dp(10));
        clearSearch.setContentDescription(LocaleController.getString(R.string.ClearButton));
        clearSearch.setFocusable(true);
        clearSearch.setOnClickListener(v -> search.setText(""));
        clearSearch.setVisibility(INVISIBLE);
        searchSurface.addView(clearSearch, LayoutHelper.createFrame(40, -1, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        LayoutParams searchParams = new LayoutParams(-1, dp(40));
        searchParams.topMargin = dp(6);
        addView(searchSurface, searchParams);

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
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearSearch.setVisibility(s.length() > 0 ? VISIBLE : INVISIBLE);
                refresh();
            }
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

    public void hideKeyboard() {
        if (search.hasFocus()) AndroidUtilities.hideKeyboard(search);
        search.clearFocus();
        requestFocus();
    }

    private String tr(String ru, String en) { return russian ? ru : en; }
    private int color(int key) { return Theme.getColor(key, provider); }

    private void selectMode(int index) {
        if (index < 0 || index >= tabs.length || mode == index) return;
        mode = index;
        if (!previewOnly) MessagesController.getMainSettings(account).edit().putInt(MODE_PREF, mode).apply();
        updateTabSelection(true);
        refresh();
    }

    private void updateTabSelection(boolean animate) {
        tabStrip.select(mode, animate);
        if (tabColorAnimator != null) {
            tabColorAnimator.cancel();
            tabColorAnimator = null;
        }
        int[] from = new int[tabs.length], to = new int[tabs.length];
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(i == mode);
            from[i] = tabs[i].getCurrentTextColor();
            to[i] = color(i == mode ? Theme.key_featuredStickers_addButton
                    : Theme.key_windowBackgroundWhiteGrayText);
            if (!animate || !isLaidOut()) tabs[i].setTextColor(to[i]);
        }
        if (animate && isLaidOut()) {
            tabColorAnimator = OriGramPreviewEditor.selectionAnimator(null, animator -> {
                float progress = (Float) animator.getAnimatedValue();
                for (int i = 0; i < tabs.length; i++) {
                    tabs[i].setTextColor(ColorUtils.blendARGB(from[i], to[i], progress));
                }
            });
            tabColorAnimator.start();
        }
    }

    @Override protected void onDetachedFromWindow() {
        updateTabSelection(false);
        super.onDetachedFromWindow();
    }

    private void refresh() {
        query = new OriGramQuickSwipe.PanelQuery(search.getText().toString());
        visible.clear();
        for (Entry entry : entries) {
            if (mode == 1 && entry.recentRank < 0 || mode == 2 && !entry.hasUnread()) continue;
            if (!query.matches(entry.searchTitle, entry.searchUsernames)) continue;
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
        final TextView title, subtitle, counter, mentionBadge;

        Row(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(0, 0, dp(8), 0);
            setClipChildren(false);
            setClipToPadding(false);
            setLayoutParams(new RecyclerView.LayoutParams(-1, dp(52)));
            setBackground(Theme.createRadSelectorDrawable(color(Theme.key_listSelector), 12, 12));
            avatar = new BackupImageView(context);
            avatar.getImageReceiver().setCurrentAccount(account);
            // Keep the 36 dp photo in its original position, but provide an
            // actual 8 dp drawing margin on every side within the row.
            avatar.setSize(dp(36), dp(36));
            addView(avatar, new LayoutParams(dp(52), dp(52)));
            LinearLayout labels = new LinearLayout(context);
            labels.setOrientation(VERTICAL);
            labels.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams textParams = new LayoutParams(0, -1, 1f);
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
            mentionBadge = new TextView(context);
            mentionBadge.setText("@");
            mentionBadge.setTextSize(13);
            mentionBadge.setTypeface(AndroidUtilities.bold());
            mentionBadge.setGravity(Gravity.CENTER);
            mentionBadge.setTextColor(color(Theme.key_chats_unreadCounterText));
            mentionBadge.setBackground(Theme.createRoundRectDrawable(dp(11), color(Theme.key_chats_unreadCounter)));
            LayoutParams mentionParams = new LayoutParams(dp(22), dp(22));
            mentionParams.leftMargin = dp(6);
            addView(mentionBadge, mentionParams);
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
            title.setText(entry.title);
            avatar.getImageReceiver().clearImage();
            // Recycled rows must never carry over another peer's custom mask.
            avatar.getImageReceiver().setOriGramAvatarShape(null);
            avatar.setRoundRadius(dp(18));
            CharSequence status = "";
            if (previewOnly) {
                avatar.setImageBitmap(OriGramPreviewAvatars.bitmap(getContext(),
                        OriGramPreviewAvatars.forSample((int) entry.id)));
            } else if (entry.topic != null) {
                ForumUtilities.setTopicIcon(getContext(), avatar.getImageReceiver(), entry.topic, true, true, provider);
                if (entry.peer instanceof TLGen_Chat) status = ((TLGen_Chat) entry.peer).title;
            } else if (entry.peer instanceof TLGen_User) {
                TLGen_User user = (TLGen_User) entry.peer;
                placeholder.setInfo(account, user);
                if (UserObject.isUserSelf(user)) {
                    placeholder.setAvatarType(AvatarDrawable.AVATAR_TYPE_SAVED);
                    avatar.getImageReceiver().setImageBitmap(placeholder);
                    status = LocaleController.getString(R.string.ChatYourSelf);
                } else {
                    avatar.setForUserOrChat(user, placeholder);
                    OriGramAvatarShape.applyTo(avatar.getImageReceiver(), user, dp(18), dp(18));
                    status = user.bot ? UserObject.getBotStatus(user) : LocaleController.formatUserStatus(account, user, new boolean[1], null);
                }
            } else if (entry.peer instanceof TLGen_Chat) {
                TLGen_Chat chat = (TLGen_Chat) entry.peer;
                placeholder.setInfo(account, chat);
                avatar.setRoundRadius(dp(ChatObject.isForum(chat) ? 13 : 18));
                avatar.setForUserOrChat(chat, placeholder);
                OriGramAvatarShape.applyTo(avatar.getImageReceiver(), chat, dp(ChatObject.isForum(chat) ? 13 : 18), dp(18));
                // The switcher is a local snapshot, so never display a loading
                // subtitle that requires a network request to resolve.
                TLGen_ChatFull full = MessagesController.getInstance(account).getChatFull(chat.id);
                if (full != null && full.participants_count > 0) {
                    status = ChatAvatarContainer.getChatSubtitle(chat, full, 0);
                } else if (chat.participants_count > 0) {
                    status = LocaleController.formatPluralString(
                            ChatObject.isChannelAndNotMegaGroup(chat) ? "Subscribers" : "Members",
                            chat.participants_count);
                } else if (full == null && ChatObject.isChannel(chat) && chat.megagroup) {
                    status = LocaleController.getString(chat.has_geo ? R.string.MegaLocation
                            : ChatObject.isPublic(chat) ? R.string.MegaPublic : R.string.MegaPrivate)
                            .toLowerCase(Locale.getDefault());
                } else {
                    status = ChatAvatarContainer.getChatSubtitle(chat, full, 0);
                }
            }
            // A result found through an alias should show that exact public username.
            // Ordinary title searches and forum topics retain their normal subtitle.
            String matchedUsername = query.matchingUsername(entry.searchTitle, entry.searchUsernames);
            if (matchedUsername != null) status = "@" + matchedUsername;
            subtitle.setText(status);
            subtitle.setVisibility(TextUtils.isEmpty(status) ? GONE : VISIBLE);
            mentionBadge.setVisibility(entry.mentions > 0 ? VISIBLE : GONE);
            mentionBadge.setContentDescription(entry.mentions > 0
                    ? OriGramSettingsStrings.ogText("quick_panel_unread_mentions") + " " + entry.mentions : null);
            counter.setVisibility(entry.unread > 0 || entry.marked ? VISIBLE : GONE);
            counter.setText(entry.unread > 999 ? "999+" : entry.unread > 0 ? String.valueOf(entry.unread) : "•");
            counter.setContentDescription(entry.unread > 0
                    ? OriGramSettingsStrings.ogText("header_swipe_sample_unread") + " " + entry.unread
                    : entry.marked ? OriGramSettingsStrings.ogText("quick_panel_marked_unread") : null);
            setOnClickListener(v -> {
                hideKeyboard();
                onSelected.accept(entry.id);
            });
        }
    }
}
