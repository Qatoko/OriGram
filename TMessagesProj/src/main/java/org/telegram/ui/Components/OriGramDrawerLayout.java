package org.telegram.ui.Components;

import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;

/** A single row model for actions and account-owned chat shortcuts. */
public final class OriGramDrawerLayout {
    public static final String RECENT = "block:recent", UNREAD = "block:unread", DRAFTS = "block:drafts";

    private OriGramDrawerLayout() {}

    public static boolean isBlock(String key) {
        return RECENT.equals(key) || UNREAD.equals(key) || DRAFTS.equals(key);
    }

    public static int blockLimit(int account, String key) {
        return RECENT.equals(key) ? OriGramDrawerChats.limit(account)
                : UNREAD.equals(key) ? OriGramDrawerChats.unreadLimit(account)
                : DRAFTS.equals(key) ? OriGramDrawerChats.draftLimit(account) : 0;
    }

    public static void setBlockLimit(int account, String key, int limit) {
        if (RECENT.equals(key)) OriGramDrawerChats.setLimit(account, limit);
        else if (UNREAD.equals(key)) OriGramDrawerChats.setUnreadLimit(account, limit);
        else if (DRAFTS.equals(key)) OriGramDrawerChats.setDraftLimit(account, limit);
    }

    public static int blockTitle(String key) {
        return RECENT.equals(key) ? org.telegram.messenger.R.string.OriGramDrawerRecentChats
                : DRAFTS.equals(key) ? org.telegram.messenger.R.string.OriGramDrawerDraftChats
                : org.telegram.messenger.R.string.OriGramDrawerUnreadChats;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_drawer_layout", 0);
    }

    private static String owner(int account) {
        long id = UserConfig.getInstance(account).getClientUserId();
        return id == 0 ? null : "user_" + id;
    }

    public static String chatKey(long did) { return "chat:" + did; }

    public static long dialogId(String key) {
        if (key == null || !key.startsWith("chat:")) return 0;
        try { return Long.parseLong(key.substring(5)); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static OriGramDrawerItems.Item action(String key) {
        for (OriGramDrawerItems.Item item : OriGramDrawerItems.Item.values())
            if (item.key.equals(key)) return item;
        return null;
    }

    private static ArrayList<ArrayList<String>> defaults(int account) {
        ArrayList<ArrayList<String>> result = new ArrayList<>();
        for (ArrayList<OriGramDrawerItems.Item> group : OriGramDrawerItems.rows()) {
            ArrayList<String> row = new ArrayList<>();
            for (OriGramDrawerItems.Item item : group) row.add(item.key);
            result.add(row);
        }
        for (long did : OriGramDrawerChats.pinned(account)) {
            ArrayList<String> row = new ArrayList<>();
            row.add(chatKey(did));
            result.add(row);
        }
        for (String key : new String[]{RECENT, UNREAD, DRAFTS}) {
            ArrayList<String> row = new ArrayList<>();
            row.add(key);
            result.add(row);
        }
        return result;
    }

    public static ArrayList<ArrayList<String>> rows(int account) {
        String owner = owner(account);
        String saved = owner == null ? null : prefs().getString(owner, null);
        return readRows(saved, defaults(account));
    }

    private static ArrayList<ArrayList<String>> readRows(String saved, ArrayList<ArrayList<String>> defaults) {
        if (saved == null) return defaults;
        LinkedHashSet<String> remaining = new LinkedHashSet<>();
        for (ArrayList<String> row : defaults) remaining.addAll(row);
        ArrayList<ArrayList<String>> result = new ArrayList<>();
        for (String serialized : saved.split(";")) {
            ArrayList<String> row = new ArrayList<>();
            for (String key : serialized.split(",")) {
                if (!remaining.remove(key)) continue;
                if (isBlock(key)) {
                    if (!row.isEmpty()) result.add(row);
                    ArrayList<String> block = new ArrayList<>();
                    block.add(key);
                    result.add(block);
                    row = new ArrayList<>();
                    continue;
                }
                if (row.size() == OriGramDrawerItems.MAX_HORIZONTAL) {
                    result.add(row);
                    row = new ArrayList<>();
                }
                row.add(key);
            }
            if (!row.isEmpty()) result.add(row);
        }
        for (String key : remaining) {
            ArrayList<String> row = new ArrayList<>();
            row.add(key);
            result.add(row);
        }
        return result;
    }

    private static int defaultPanel(String key) {
        return action(key) != null ? OriGramDrawerItems.LEFT : OriGramDrawerItems.RIGHT;
    }

    /** Overrides are account-owned and only affect the split mode. */
    public static int panelFor(int account, String key) {
        int side = defaultPanel(key);
        String owner = owner(account);
        if (owner != null && prefs().getStringSet(owner + "_opposite", java.util.Collections.emptySet()).contains(key))
            return side == OriGramDrawerItems.LEFT ? OriGramDrawerItems.RIGHT : OriGramDrawerItems.LEFT;
        return side;
    }

    public static void setPanel(int account, String key, int side) {
        String owner = owner(account);
        if (owner == null || key == null || side != OriGramDrawerItems.LEFT && side != OriGramDrawerItems.RIGHT) return;
        HashSet<String> opposite = new HashSet<>(prefs().getStringSet(owner + "_opposite", java.util.Collections.emptySet()));
        if (side == defaultPanel(key)) opposite.remove(key);
        else opposite.add(key);
        prefs().edit().putStringSet(owner + "_opposite", opposite).apply();
    }

    /** Save the initial split arrangement on first use, before shared rows can change. */
    public static void ensureSplitLayout(int account) {
        String owner = owner(account);
        if (owner == null || OriGramDrawerItems.side() != OriGramDrawerItems.SPLIT
                || prefs().contains(owner + "_split_rows")) return;
        save(account, splitRows(account), null, OriGramDrawerItems.LEFT);
    }

    /**
     * Split mixed rows into independent rows, so a group on the other side
     * cannot occupy its slots. Retain the shared arrangement as a migration source.
     */
    private static ArrayList<ArrayList<String>> splitRows(int account) {
        String owner = owner(account);
        String saved = owner == null ? null : prefs().getString(owner + "_split_rows", null);
        ArrayList<ArrayList<String>> source = saved == null ? rows(account) : readRows(saved, defaults(account));
        ArrayList<ArrayList<String>> result = new ArrayList<>();
        for (ArrayList<String> row : source) {
            ArrayList<String> left = new ArrayList<>(), right = new ArrayList<>();
            for (String key : row) {
                (panelFor(account, key) == OriGramDrawerItems.LEFT ? left : right).add(key);
            }
            if (!left.isEmpty()) result.add(left);
            if (!right.isEmpty()) result.add(right);
        }
        return result;
    }

    public static ArrayList<ArrayList<String>> rowsForPanel(int account, int panel) {
        if (panel == OriGramDrawerItems.BOTH) return rows(account);
        ArrayList<ArrayList<String>> rows = splitRows(account);
        rows.removeIf(row -> panelFor(account, row.get(0)) != panel);
        return rows;
    }

    private static ArrayList<ArrayList<String>> editingRows(int account) {
        return OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT ? splitRows(account) : rows(account);
    }

    private static ArrayList<String> find(ArrayList<ArrayList<String>> rows, String key) {
        for (ArrayList<String> row : rows) if (row.contains(key)) return row;
        return null;
    }

    public static boolean visible(int account, String key) {
        if (isBlock(key)) return blockLimit(account, key) > 0;
        OriGramDrawerItems.Item item = action(key);
        return item == null ? dialogId(key) != 0 : OriGramDrawerItems.isVisible(item);
    }

    public static boolean canMove(int account, String source, String target, boolean join) {
        if (source == null || target == null || !visible(account, source) || !visible(account, target)
                || join && (isBlock(source) || isBlock(target))) return false;
        if (owner(account) == null) return false;
        ArrayList<ArrayList<String>> rows = editingRows(account);
        ArrayList<String> from = find(rows, source), to = find(rows, target);
        if (from == null || to == null) return false;
        if (source.equals(target)) return !join && from.size() > 1;
        return !join || from == to || to.size() < OriGramDrawerItems.MAX_HORIZONTAL;
    }

    public static boolean move(int account, String source, String target, boolean join, boolean before) {
        if (!canMove(account, source, target, join)) return false;
        ArrayList<ArrayList<String>> rows = editingRows(account);
        ArrayList<String> from = find(rows, source), to = find(rows, target);
        int targetPanel = OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT
                ? panelFor(account, target) : OriGramDrawerItems.BOTH;
        from.remove(source);
        if (from.isEmpty()) rows.remove(from);
        if (join) {
            int index = to.indexOf(target);
            to.add(before ? index : index + 1, source);
        } else {
            ArrayList<String> row = new ArrayList<>();
            row.add(source);
            int index = rows.indexOf(to);
            rows.add(before ? index : index + 1, row);
        }
        save(account, rows, source, targetPanel);
        return true;
    }

    public static boolean canMoveToPanel(int account, String source, int panel) {
        return owner(account) != null && OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT
                && (panel == OriGramDrawerItems.LEFT || panel == OriGramDrawerItems.RIGHT)
                && source != null && visible(account, source) && find(splitRows(account), source) != null;
    }

    /** A heading accepts a standalone row, even when its panel contains no items. */
    public static boolean moveToPanel(int account, String source, int panel) {
        if (!canMoveToPanel(account, source, panel)) return false;
        ArrayList<ArrayList<String>> rows = splitRows(account);
        ArrayList<String> from = find(rows, source);
        from.remove(source);
        if (from.isEmpty()) rows.remove(from);
        int index = rows.size();
        outer: for (int i = 0; i < rows.size(); i++) {
            for (String key : rows.get(i)) {
                if (visible(account, key) && panelFor(account, key) == panel) {
                    index = i;
                    break outer;
                }
            }
        }
        ArrayList<String> row = new ArrayList<>();
        row.add(source);
        rows.add(index, row);
        save(account, rows, source, panel);
        return true;
    }

    /** Append newly added shortcuts or enabled blocks to the requested layout. */
    public static void appendToPanel(int account, java.util.List<String> keys, int panel) {
        String owner = owner(account);
        boolean split = OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT;
        if (owner == null || (split ? panel != OriGramDrawerItems.LEFT && panel != OriGramDrawerItems.RIGHT
                : panel != OriGramDrawerItems.BOTH)) return;
        ArrayList<ArrayList<String>> rows = split ? splitRows(account) : rows(account);
        HashSet<String> opposite = new HashSet<>(prefs().getStringSet(owner + "_opposite", java.util.Collections.emptySet()));
        for (String key : keys) {
            ArrayList<String> from = find(rows, key);
            if (from == null || !visible(account, key) || dialogId(key) == 0 && !isBlock(key)) continue;
            from.remove(key);
            if (from.isEmpty()) rows.remove(from);
            ArrayList<String> row = new ArrayList<>();
            row.add(key);
            rows.add(row);
            if (split) {
                if (panel == defaultPanel(key)) opposite.remove(key);
                else opposite.add(key);
            }
        }
        if (split) prefs().edit().putString(owner + "_split_rows", encodeRows(rows))
                .putStringSet(owner + "_opposite", opposite).apply();
        else save(account, rows);
    }

    private static void save(int account, ArrayList<ArrayList<String>> rows) {
        save(account, rows, null, OriGramDrawerItems.BOTH);
    }

    private static String encodeRows(ArrayList<ArrayList<String>> rows) {
        StringBuilder text = new StringBuilder();
        HashSet<String> seen = new HashSet<>();
        for (ArrayList<String> row : rows) {
            StringBuilder line = new StringBuilder();
            for (String key : row) {
                if (!seen.add(key)) continue;
                if (line.length() != 0) line.append(',');
                line.append(key);
            }
            if (line.length() == 0) continue;
            if (text.length() != 0) text.append(';');
            text.append(line);
        }
        return text.toString();
    }

    private static void save(int account, ArrayList<ArrayList<String>> rows, String moved, int panel) {
        String owner = owner(account);
        if (owner == null) return;
        // A split edit never overwrites the layout used by the other modes.
        String layoutKey = panel == OriGramDrawerItems.BOTH ? owner : owner + "_split_rows";
        SharedPreferences.Editor edit = prefs().edit().putString(layoutKey, encodeRows(rows));
        if (moved != null && (panel == OriGramDrawerItems.LEFT || panel == OriGramDrawerItems.RIGHT)) {
            HashSet<String> opposite = new HashSet<>(prefs().getStringSet(owner + "_opposite", java.util.Collections.emptySet()));
            if (panel == defaultPanel(moved)) opposite.remove(moved);
            else opposite.add(moved);
            edit.putStringSet(owner + "_opposite", opposite);
        }
        edit.apply();
    }

    public static void persist(int account) {
        String owner = owner(account);
        if (owner == null) return;
        // Pin/unpin is shared; sanitize saved rows in both layouts independently.
        ArrayList<ArrayList<String>> split = prefs().contains(owner + "_split_rows")
                ? splitRows(account) : null;
        save(account, rows(account));
        if (split != null) save(account, split, null, OriGramDrawerItems.LEFT);
    }

    private static String collapsedKey(String owner, int panel) {
        return owner + "_collapsed_" + panel;
    }

    public static boolean rememberCollapsedSections(int account) {
        String owner = owner(account);
        return owner != null && prefs().getBoolean(owner + "_remember_collapsed", false);
    }

    public static void setRememberCollapsedSections(int account, boolean remember) {
        String owner = owner(account);
        if (owner == null) return;
        SharedPreferences.Editor edit = prefs().edit().putBoolean(owner + "_remember_collapsed", remember);
        if (!remember) clearCollapsedSections(edit, owner);
        edit.apply();
    }

    private static void clearCollapsedSections(SharedPreferences.Editor edit, String owner) {
        for (int panel : new int[]{OriGramDrawerItems.LEFT, OriGramDrawerItems.RIGHT, OriGramDrawerItems.BOTH})
            edit.remove(collapsedKey(owner, panel));
    }

    public static HashSet<String> collapsedSections(int account, int panel) {
        String owner = owner(account);
        HashSet<String> result = new HashSet<>();
        if (owner == null || !rememberCollapsedSections(account)) return result;
        for (String key : prefs().getStringSet(collapsedKey(owner, panel), java.util.Collections.emptySet())) {
            if (isBlock(key)) result.add(key);
        }
        return result;
    }

    public static void saveCollapsedSections(int account, int panel, java.util.Set<String> sections) {
        String owner = owner(account);
        if (owner == null || !rememberCollapsedSections(account)) return;
        HashSet<String> valid = new HashSet<>(sections);
        valid.removeIf(key -> !isBlock(key));
        SharedPreferences.Editor edit = prefs().edit();
        if (valid.isEmpty()) edit.remove(collapsedKey(owner, panel));
        else edit.putStringSet(collapsedKey(owner, panel), valid);
        edit.apply();
    }

    public static void reset(int account) {
        String owner = owner(account);
        if (owner == null) return;
        SharedPreferences.Editor edit = prefs().edit().remove(owner).remove(owner + "_opposite")
                .remove(owner + "_split_rows").remove(owner + "_remember_collapsed");
        clearCollapsedSections(edit, owner);
        edit.apply();
    }
}
