package org.telegram.ui.Components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The real navigation action area and the settings sample share the same rows. */
public final class OriGramDrawerContent {
    private OriGramDrawerContent() {}
    private static int dp(float v) { return AndroidUtilities.dp(v); }

    public static void populate(LinearLayout host, Theme.ResourcesProvider provider, int account, boolean dark,
                                int panel,
                                Predicate<OriGramDrawerItems.Item> available,
                                Consumer<OriGramDrawerItems.Item> action,
                                java.util.function.LongConsumer openChat,
                                java.util.function.BiPredicate<View, Long> chatMenu) {
        host.removeAllViews();
        for (ArrayList<String> group : OriGramDrawerLayout.rowsForPanel(account, panel)) {
            if (group.size() == 1 && OriGramDrawerLayout.isBlock(group.get(0))) {
                String key = group.get(0);
                if (OriGramDrawerLayout.blockLimit(account, key) > 0) {
                    ChatSection section = new ChatSection(host.getContext(), provider, account, key, openChat, chatMenu);
                    host.addView(section, new LinearLayout.LayoutParams(-1, -2));
                    section.refresh();
                }
                continue;
            }
            ArrayList<String> shown = new ArrayList<>();
            for (String key : group) {
                OriGramDrawerItems.Item item = OriGramDrawerLayout.action(key);
                if (item != null ? OriGramDrawerItems.isVisible(item) && available.test(item)
                        : OriGramDrawerChats.chatArguments(account, OriGramDrawerLayout.dialogId(key)) != null) {
                    shown.add(key);
                }
            }
            if (shown.isEmpty()) continue;
            boolean compact = shown.size() > 1;
            LinearLayout row = new LinearLayout(host.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (String key : shown) {
                OriGramDrawerItems.Item item = OriGramDrawerLayout.action(key);
                View cell;
                if (item != null) {
                    cell = createCell(host.getContext(), provider, item.icon(dark),
                            LocaleController.getString(item.label(dark)), compact, () -> action.accept(item));
                } else {
                    long did = OriGramDrawerLayout.dialogId(key);
                    cell = OriGramDrawerChats.createCell(host.getContext(), provider, account, did, compact,
                            () -> openChat.accept(did));
                    if (cell != null && chatMenu != null)
                        cell.setOnLongClickListener(view -> chatMenu.test(view, did));
                }
                if (cell == null) continue;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(cellHeightDp(compact)), 1f);
                if (row.getChildCount() != 0) lp.leftMargin = dp(4);
                row.addView(cell, lp);
            }
            if (row.getChildCount() > 0) host.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** Only dynamic blocks whose membership changed are rebuilt; ordinary rows stay in place. */
    private static final class ChatSection extends LinearLayout {
        private final Theme.ResourcesProvider provider;
        private final int account;
        private final String key;
        private final java.util.function.LongConsumer openChat;
        private final java.util.function.BiPredicate<View, Long> chatMenu;
        private ArrayList<Long> shown;

        ChatSection(Context context, Theme.ResourcesProvider provider, int account,
                    String key, java.util.function.LongConsumer openChat,
                    java.util.function.BiPredicate<View, Long> chatMenu) {
            super(context);
            this.provider = provider;
            this.account = account;
            this.key = key;
            this.openChat = openChat;
            this.chatMenu = chatMenu;
            setOrientation(VERTICAL);
        }

        void refresh() {
            ArrayList<Long> ids = OriGramDrawerLayout.RECENT.equals(key)
                    ? OriGramDrawerChats.recent(account) : OriGramDrawerChats.unread(account);
            if (!ids.equals(shown)) {
                removeAllViews();
                shown = new ArrayList<>();
                for (long did : ids) {
                    View row = OriGramDrawerChats.createRow(getContext(), provider, account, did,
                            () -> openChat.accept(did));
                    if (row == null) continue;
                    if (chatMenu != null) row.setOnLongClickListener(view -> chatMenu.test(view, did));
                    if (shown.isEmpty()) {
                        addView(OriGramSettingsCapsules.heading(getContext(), provider,
                                LocaleController.getString(OriGramDrawerLayout.blockTitle(key))),
                                new LinearLayout.LayoutParams(-1, -2));
                    }
                    shown.add(did);
                    addView(row, new LinearLayout.LayoutParams(-1, -2));
                }
                setVisibility(shown.isEmpty() ? GONE : VISIBLE);
            } else {
                for (int i = 0; i < getChildCount(); i++) refreshChats(getChildAt(i));
            }
        }
    }

    static void refreshChats(View view) {
        if (view instanceof ChatSection) {
            ((ChatSection) view).refresh();
        } else if (view instanceof OriGramDrawerChats.ChatCell) {
            ((OriGramDrawerChats.ChatCell) view).refreshUnread();
        } else if (view instanceof LinearLayout) {
            LinearLayout group = (LinearLayout) view;
            for (int i = 0; i < group.getChildCount(); i++) refreshChats(group.getChildAt(i));
        }
    }

    public static int cellHeightDp(boolean compact) {
        return compact && OriGramDrawerItems.horizontalCaptions() ? 78 : 50;
    }

    public static View createCell(Context context, Theme.ResourcesProvider provider, int icon,
                             CharSequence label, boolean compact, Runnable action) {
        int ink = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider);
        LinearLayout cell = new LinearLayout(context);
        boolean captions = compact && OriGramDrawerItems.horizontalCaptions();
        cell.setOrientation(captions ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        cell.setGravity(compact ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        cell.setPadding(dp(compact ? 4 : 14), dp(captions ? 6 : 10), dp(compact ? 4 : 14), dp(captions ? 6 : 10));
        cell.setMinimumHeight(dp(cellHeightDp(compact)));
        cell.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(18), 0,
                Theme.getColor(Theme.key_listSelector, provider), 0xFF000000));
        ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(ink));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        if (!compact || captions) {
            TextView title = new TextView(context);
            title.setText(label);
            title.setTextSize(captions ? 11 : 16);
            title.setTextColor(ink);
            title.setGravity(captions ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = captions
                    ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f);
            if (captions) lp.topMargin = dp(4);
            else lp.leftMargin = dp(16);
            title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(title, lp);
        }
        cell.setContentDescription(label);
        if (action != null) {
            cell.setFocusable(true);
            cell.setOnClickListener(v -> action.run());
            if (compact && Build.VERSION.SDK_INT >= 26) cell.setTooltipText(label);
        }
        return cell;
    }
}
