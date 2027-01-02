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
                                java.util.function.BiPredicate<View, Long> chatMenu,
                                java.util.Collection<Long> localDrafts,
                                java.util.Set<String> collapsedSections, Runnable onSectionsChanged) {
        host.removeAllViews();
        for (ArrayList<String> group : OriGramDrawerLayout.rowsForPanel(account, panel)) {
            if (group.size() == 1 && OriGramDrawerLayout.isBlock(group.get(0))) {
                String key = group.get(0);
                if (OriGramDrawerLayout.blockLimit(account, key) > 0) {
                    ChatSection section = new ChatSection(host.getContext(), provider, account, key, openChat, chatMenu,
                            collapsedSections, onSectionsChanged);
                    host.addView(section, new LinearLayout.LayoutParams(-1, -2));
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
                    if (item == OriGramDrawerItems.Item.SETTINGS) cell.setTag(item);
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
            if (row.getChildCount() > 0) host.addView(row, cellRowParams());
        }
        refreshChats(host, account, localDrafts);
    }

    private static LinearLayout.LayoutParams cellRowParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        if (OriGramDrawerItems.cellSurfaces()) lp.bottomMargin = dp(4);
        return lp;
    }

    /** Reconcile dynamic sections by dialog identity rather than recreating every avatar. */
    private static final class ChatSection extends LinearLayout {
        private final Theme.ResourcesProvider provider;
        private final int account;
        private final String key;
        private final java.util.function.LongConsumer openChat;
        private final java.util.function.BiPredicate<View, Long> chatMenu;
        private final java.util.LinkedHashMap<Long, View> cells = new java.util.LinkedHashMap<>();
        private final OriGramActionButton heading;
        private final OriGramSettingsCapsules.DependencyRows chatRows;
        private final OriGramSettingsCapsules.Dependency expansion;
        private final java.util.Set<String> collapsedSections;
        private final String label;
        private int displayedCount = -1;

        ChatSection(Context context, Theme.ResourcesProvider provider, int account,
                    String key, java.util.function.LongConsumer openChat,
                    java.util.function.BiPredicate<View, Long> chatMenu,
                    java.util.Set<String> collapsedSections, Runnable onSectionsChanged) {
            super(context);
            this.provider = provider;
            this.account = account;
            this.key = key;
            this.openChat = openChat;
            this.chatMenu = chatMenu;
            this.collapsedSections = collapsedSections;
            setOrientation(VERTICAL);
            label = LocaleController.getString(OriGramDrawerLayout.blockTitle(key));
            heading = new OriGramActionButton(context, provider, OriGramActionButton.Kind.EXPAND, label);
            heading.setExpanded(!collapsedSections.contains(key));
            addView(heading, new LinearLayout.LayoutParams(-1, -2));
            chatRows = new OriGramSettingsCapsules.DependencyRows(context);
            addView(chatRows, new LinearLayout.LayoutParams(-1, -2));
            expansion = OriGramSettingsCapsules.dynamicDependency(this, chatRows);
            expansion.setExpanded(!collapsedSections.contains(key), false);
            heading.setOnClickListener(v -> {
                boolean expand = collapsedSections.remove(key);
                if (!expand) collapsedSections.add(key);
                if (onSectionsChanged != null) onSectionsChanged.run();
                heading.setExpanded(expand);
                expansion.setExpanded(expand, true);
            });
            setVisibility(GONE);
        }

        void refresh(ArrayList<Long> ids, java.util.Set<Long> draftIds) {
            java.util.HashSet<Long> wanted = new java.util.HashSet<>(ids);
            if (!cells.keySet().equals(wanted)) expansion.contentWillChange();
            java.util.Iterator<java.util.Map.Entry<Long, View>> iterator = cells.entrySet().iterator();
            while (iterator.hasNext()) {
                java.util.Map.Entry<Long, View> entry = iterator.next();
                if (!wanted.contains(entry.getKey())) {
                    chatRows.removeView(entry.getValue());
                    iterator.remove();
                }
            }
            int position = 0;
            for (long did : ids) {
                View row = cells.get(did);
                if (row == null) {
                    row = OriGramDrawerChats.createRow(getContext(), provider, account, did,
                            () -> openChat.accept(did));
                    if (row == null) continue;
                    if (chatMenu != null) row.setOnLongClickListener(view -> chatMenu.test(view, did));
                    cells.put(did, row);
                    chatRows.addView(row, position, cellRowParams());
                } else {
                    int oldPosition = chatRows.indexOfChild(row);
                    if (oldPosition != position) {
                        expansion.contentWillChange();
                        chatRows.removeView(row);
                        chatRows.addView(row, position, cellRowParams());
                    }
                }
                if (row instanceof OriGramDrawerChats.ChatCell) {
                    ((OriGramDrawerChats.ChatCell) row).refreshState(draftIds);
                }
                position++;
            }
            if (displayedCount != cells.size()) {
                displayedCount = cells.size();
                heading.setText(label + " · " + displayedCount);
            }
            setVisibility(cells.isEmpty() ? GONE : VISIBLE);
        }
    }

    static void refreshChats(View view, int account, java.util.Collection<Long> localDrafts) {
        if (!(view instanceof LinearLayout)) return;
        LinearLayout host = (LinearLayout) view;
        ChatSection recent = null, unread = null, drafts = null;
        java.util.Map<Long, Integer> dates = java.util.Collections.emptyMap();
        // Avoid loading native voice inventory for a navigation-only panel.
        for (int i = 0; i < host.getChildCount(); i++) {
            if (hasChatContent(host.getChildAt(i))) {
                if (OriGramDrawerItems.draftIndicator()) {
                    dates = OriGramDrawerChats.draftDates(account, localDrafts);
                    break;
                }
                View child = host.getChildAt(i);
                if (child instanceof ChatSection && OriGramDrawerLayout.DRAFTS.equals(((ChatSection) child).key)) {
                    dates = OriGramDrawerChats.draftDates(account, localDrafts);
                    break;
                }
            }
        }
        java.util.Set<Long> draftIds = dates.keySet();
        for (int i = 0; i < host.getChildCount(); i++) {
            View child = host.getChildAt(i);
            if (child instanceof ChatSection) {
                ChatSection section = (ChatSection) child;
                if (OriGramDrawerLayout.RECENT.equals(section.key)) recent = section;
                else if (OriGramDrawerLayout.UNREAD.equals(section.key)) unread = section;
                else if (OriGramDrawerLayout.DRAFTS.equals(section.key)) drafts = section;
            } else {
                refreshCell(child, draftIds);
            }
        }
        // A pending draft takes priority over unread and recent in this drawer.
        // Sections on the opposite side remain independent.
        java.util.HashSet<Long> used = new java.util.HashSet<>();
        if (drafts != null) {
            drafts.refresh(OriGramDrawerChats.drafts(drafts.account, dates), draftIds);
            used.addAll(drafts.cells.keySet());
        }
        if (unread != null) {
            unread.refresh(OriGramDrawerChats.unread(unread.account, used), draftIds);
            used.addAll(unread.cells.keySet());
        }
        if (recent != null) recent.refresh(OriGramDrawerChats.recent(recent.account, used), draftIds);
    }

    private static boolean hasChatContent(View view) {
        if (view instanceof ChatSection || view instanceof OriGramDrawerChats.ChatCell) return true;
        if (view instanceof LinearLayout) {
            LinearLayout group = (LinearLayout) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasChatContent(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void refreshCell(View view, java.util.Set<Long> draftIds) {
        if (view instanceof OriGramDrawerChats.ChatCell) {
            ((OriGramDrawerChats.ChatCell) view).refreshState(draftIds);
        } else if (view instanceof LinearLayout) {
            LinearLayout group = (LinearLayout) view;
            for (int i = 0; i < group.getChildCount(); i++) refreshCell(group.getChildAt(i), draftIds);
        }
    }

    static android.graphics.drawable.Drawable cellBackground(Theme.ResourcesProvider provider) {
        return Theme.createSimpleSelectorRoundRectDrawable(dp(18),
                OriGramDrawerItems.cellSurfaces() ? Theme.getColor(Theme.key_windowBackgroundGray, provider) : 0,
                Theme.getColor(Theme.key_listSelector, provider), 0xFF000000);
    }

    public static int cellHeightDp(boolean compact) {
        int baseHeight = compact && OriGramDrawerItems.horizontalCaptions() ? 78 : 50;
        return baseHeight + (OriGramDrawerItems.tallCells() ? 10 : 0);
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
        cell.setBackground(cellBackground(provider));
        ImageView image = new ImageView(context);
        OriGramInlineLabelIcon.setImage(image, icon);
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
