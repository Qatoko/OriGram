package org.telegram.ui.Components;

import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Stable action identities shared by the real drawer and its local editor. */
public final class OriGramDrawerItems {
    private static final String PREFS = "origram_drawer", ORDER = "order", HIDDEN = "hidden", JOINS = "joins",
            SHOWN = "shown_optional", CAPTIONS = "horizontal_captions",
            SIDE = "side", EDGE = "edge_gesture", PROFILE_SIDE = "profile_side", COMPACT_PROFILE = "compact_profile",
            PROFILE_SURFACE = "profile_surface", CELL_SURFACES = "cell_surfaces", TALL_CELLS = "tall_cells", SCRIM = "scrim", WIDTH = "width_mode", CORNERS = "corners_mode",
            UNREAD_BADGES = "unread_badges", MUTE_INDICATOR = "mute_indicator", DRAFT_INDICATOR = "draft_indicator";
    public static final int LEFT = 0, RIGHT = 1, BOTH = 2, SPLIT = 3;
    public static final int MAX_HORIZONTAL = 4;

    public enum Item {
        COMPOSE("compose", R.drawable.filled_fab_compose_32, R.string.NewMessageTitle),
        SAVED("saved", R.drawable.outline_saved_24, R.string.SavedMessages),
        ARCHIVE("archive", R.drawable.msg_archive, R.string.ArchivedChats),
        GROUP("group", R.drawable.outline_groups_24, R.string.NewGroup),
        CHANNEL("channel", R.drawable.msg_channel, R.string.NewChannel),
        CONTACTS("contacts", R.drawable.msg_contacts, R.string.Contacts),
        CALLS("calls", R.drawable.msg_calls, R.string.Calls),
        SETTINGS("settings", R.drawable.msg_settings_old, R.string.Settings),
        THEME("theme", R.drawable.menu_night_mode_24, R.string.SwitchThemeToNight),
        FOLDERS("folders", R.drawable.msg2_folder, R.string.Filters, false),
        APPEARANCE("appearance", R.drawable.msg2_discussion, R.string.ChatSettings, false),
        NOTIFICATIONS("notifications", R.drawable.msg2_notifications, R.string.NotificationsAndSounds, false),
        PRIVACY("privacy", R.drawable.msg2_secret, R.string.PrivacySettings, false),
        DATA("data", R.drawable.msg2_data, R.string.DataSettings, false),
        STORAGE("storage", R.drawable.msg2_data, R.string.StorageUsage, false),
        PROXY("proxy", R.drawable.msg2_data, R.string.ProxySettings, false),
        DEVICES("devices", R.drawable.msg2_devices, R.string.Devices, false),
        LANGUAGE("language", R.drawable.msg2_language, R.string.Language, false),
        EDIT_DRAWER("edit_drawer", R.drawable.msg_settings_old, R.string.OriGramDrawerTitle, false),
        DRAFT_INVENTORY("draft_inventory", R.drawable.filled_fab_compose_32, R.string.OriGramDrawerDraftInventory, false);

        public final String key;
        private final int icon, label;
        private final boolean defaultVisible;
        Item(String key, int icon, int label) {
            this(key, icon, label, true);
        }
        Item(String key, int icon, int label, boolean defaultVisible) {
            this.key = key;
            this.icon = icon;
            this.label = label;
            this.defaultVisible = defaultVisible;
        }
        public int icon(boolean dark) {
            int event = OriGramNativeHolidayEffects.drawerEvent();
            if (event >= 0) switch (this) {
                case GROUP: return event == 0 ? R.drawable.msg_groups_ny : event == 1 ? R.drawable.msg_groups_14 : R.drawable.msg_groups_hw;
                case CONTACTS: return event == 0 ? R.drawable.msg_contacts_ny : event == 1 ? R.drawable.msg_contacts_14 : R.drawable.msg_contacts_hw;
                case CALLS: return event == 0 ? R.drawable.msg_calls_ny : event == 1 ? R.drawable.msg_calls_14 : R.drawable.msg_calls_hw;
                case SAVED: return event == 0 ? R.drawable.msg_saved_ny : event == 1 ? R.drawable.msg_saved_14 : R.drawable.msg_saved_hw;
                case SETTINGS: return event == 0 ? R.drawable.msg_settings_ny : event == 1 ? R.drawable.msg_settings_14 : R.drawable.msg_settings_hw;
            }
            return this == THEME && dark ? R.drawable.menu_day_mode_24 : icon;
        }
        public int label(boolean dark) {
            return this == THEME && dark ? R.string.SwitchThemeToDay : label;
        }
    }

    private OriGramDrawerItems() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }

    public static ArrayList<Item> order() {
        ArrayList<Item> result = new ArrayList<>();
        for (String key : prefs().getString(ORDER, "").split(",")) {
            for (Item item : Item.values()) {
                if (item.key.equals(key) && !result.contains(item)) result.add(item);
            }
        }
        for (Item item : Item.values()) if (!result.contains(item)) result.add(item);
        // Retire the redundant all-drafts screen, not the per-chat drafts.
        result.remove(Item.DRAFT_INVENTORY);
        return result;
    }

    public static ArrayList<Item> visibleItems() {
        ArrayList<Item> result = order();
        result.removeIf(item -> !isVisible(item));
        return result;
    }

    public static boolean isVisible(Item item) {
        if (item == Item.DRAFT_INVENTORY) return false;
        SharedPreferences preferences = prefs();
        if (preferences.getStringSet(HIDDEN, java.util.Collections.emptySet()).contains(item.key)) return false;
        return item.defaultVisible || preferences.getStringSet(SHOWN, java.util.Collections.emptySet()).contains(item.key);
    }

    public static void setVisible(Item item, boolean visible) {
        if (item == Item.DRAFT_INVENTORY) return;
        SharedPreferences preferences = prefs();
        Set<String> hidden = new HashSet<>(preferences.getStringSet(HIDDEN, java.util.Collections.emptySet()));
        Set<String> shown = new HashSet<>(preferences.getStringSet(SHOWN, java.util.Collections.emptySet()));
        if (visible) {
            hidden.remove(item.key);
            if (!item.defaultVisible) shown.add(item.key);
        } else {
            if (item.defaultVisible) hidden.add(item.key);
            shown.remove(item.key);
        }
        preferences.edit().putStringSet(HIDDEN, hidden).putStringSet(SHOWN, shown).apply();
    }

    public static void setOrder(List<Item> items) {
        StringBuilder value = new StringBuilder();
        HashSet<Item> seen = new HashSet<>();
        for (Item item : items) {
            if (item == null || !seen.add(item)) continue;
            if (value.length() > 0) value.append(',');
            value.append(item.key);
        }
        prefs().edit().putString(ORDER, value.toString()).apply();
    }

    private static String joinKey(Item before, Item after) {
        return before.key + ":" + after.key;
    }

    /** Explicit neighbouring pairs; hiding an item does not destroy its group. */
    public static ArrayList<ArrayList<Item>> rows() {
        ArrayList<ArrayList<Item>> rows = new ArrayList<>();
        Set<String> joins = prefs().getStringSet(JOINS, java.util.Collections.emptySet());
        Item previous = null;
        ArrayList<Item> row = null;
        for (Item item : order()) {
            if (row == null || row.size() >= MAX_HORIZONTAL || !joins.contains(joinKey(previous, item))) {
                row = new ArrayList<>();
                rows.add(row);
            }
            row.add(item);
            previous = item;
        }
        return rows;
    }

    public static boolean joinsPrevious(Item item) {
        for (ArrayList<Item> row : rows()) {
            int index = row.indexOf(item);
            if (index >= 0) return index > 0;
        }
        return false;
    }

    public static boolean canJoinPrevious(Item item) {
        ArrayList<ArrayList<Item>> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            ArrayList<Item> row = rows.get(i);
            int index = row.indexOf(item);
            if (index >= 0) return index > 0 || i > 0
                    && rows.get(i - 1).size() + row.size() <= MAX_HORIZONTAL;
        }
        return false;
    }

    public static void setJoinedPrevious(Item item, boolean joined) {
        ArrayList<Item> order = order();
        int index = order.indexOf(item);
        if (index <= 0 || joined && !canJoinPrevious(item)) return;
        Set<String> joins = new HashSet<>(prefs().getStringSet(JOINS, java.util.Collections.emptySet()));
        String key = joinKey(order.get(index - 1), item);
        if (joined) joins.add(key);
        else joins.remove(key);
        prefs().edit().putStringSet(JOINS, joins).apply();
    }

    /** Keep valid neighbouring groups after a completed reorder. */
    public static void normalizeGroups() {
        Set<String> joins = new HashSet<>();
        for (ArrayList<Item> row : rows()) {
            for (int i = 1; i < row.size(); i++) joins.add(joinKey(row.get(i - 1), row.get(i)));
        }
        prefs().edit().putStringSet(JOINS, joins).apply();
    }

    private static ArrayList<Item> rowOf(ArrayList<ArrayList<Item>> rows, Item item) {
        for (ArrayList<Item> row : rows) if (row.contains(item)) return row;
        return null;
    }

    public static boolean canMove(Item source, Item target, boolean join) {
        if (source == null || target == null || !isVisible(source) || !isVisible(target)) return false;
        ArrayList<ArrayList<Item>> rows = rows();
        ArrayList<Item> from = rowOf(rows, source), to = rowOf(rows, target);
        if (from == null || to == null) return false;
        if (source == target) return !join && from.size() > 1;
        return !join || from == to || to.size() < MAX_HORIZONTAL;
    }

    /** Move one action, keeping the other members of both rows together.
     * Save the flattened order and joins in one preference transaction. */
    public static boolean move(Item source, Item target, boolean join, boolean before) {
        if (!canMove(source, target, join)) return false;
        ArrayList<ArrayList<Item>> rows = rows();
        ArrayList<Item> from = rowOf(rows, source), to = rowOf(rows, target);
        if (from == null || to == null) return false;
        from.remove(source);
        if (from.isEmpty()) rows.remove(from);
        if (join) {
            int index = to.indexOf(target);
            to.add(before ? index : index + 1, source);
        } else {
            ArrayList<Item> row = new ArrayList<>();
            row.add(source);
            int index = rows.indexOf(to);
            rows.add(before ? index : index + 1, row);
        }
        StringBuilder order = new StringBuilder();
        HashSet<String> joins = new HashSet<>();
        for (ArrayList<Item> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                Item item = row.get(i);
                if (order.length() > 0) order.append(',');
                order.append(item.key);
                if (i > 0) joins.add(joinKey(row.get(i - 1), item));
            }
        }
        prefs().edit().putString(ORDER, order.toString()).putStringSet(JOINS, joins).apply();
        return true;
    }

    public static boolean horizontalCaptions() {
        return prefs().getBoolean(CAPTIONS, false);
    }

    public static void setHorizontalCaptions(boolean value) {
        prefs().edit().putBoolean(CAPTIONS, value).apply();
    }

    public static int side() {
        return Math.max(LEFT, Math.min(SPLIT, prefs().getInt(SIDE, LEFT)));
    }

    public static void setSide(int side) {
        int next = Math.max(LEFT, Math.min(SPLIT, side));
        SharedPreferences.Editor edit = prefs().edit().putInt(SIDE, next);
        if (next == SPLIT && side() != SPLIT) edit.putBoolean(EDGE, true);
        edit.apply();
    }

    /** Profile and account switching remain together and appear once in split mode. */
    public static int profileSide() {
        return prefs().getInt(PROFILE_SIDE, LEFT) == RIGHT ? RIGHT : LEFT;
    }

    public static void setProfileSide(int side) {
        prefs().edit().putInt(PROFILE_SIDE, side == RIGHT ? RIGHT : LEFT).apply();
    }

    public static boolean compactProfile() {
        return prefs().getBoolean(COMPACT_PROFILE, false);
    }

    public static void setCompactProfile(boolean compact) {
        prefs().edit().putBoolean(COMPACT_PROFILE, compact).apply();
    }

    public static boolean profileSurface() {
        return prefs().getBoolean(PROFILE_SURFACE, true);
    }

    public static void setProfileSurface(boolean visible) {
        prefs().edit().putBoolean(PROFILE_SURFACE, visible).apply();
    }

    public static boolean cellSurfaces() {
        return prefs().getBoolean(CELL_SURFACES, false);
    }

    public static void setCellSurfaces(boolean visible) {
        prefs().edit().putBoolean(CELL_SURFACES, visible).apply();
    }

    public static boolean tallCells() {
        return prefs().getBoolean(TALL_CELLS, false);
    }

    public static void setTallCells(boolean enabled) {
        prefs().edit().putBoolean(TALL_CELLS, enabled).apply();
    }

    public static int scrimMode() {
        int mode = prefs().getInt(SCRIM, 1);
        return mode >= 0 && mode <= 2 ? mode : 1;
    }

    public static void setScrimMode(int mode) {
        if (mode >= 0 && mode <= 2) prefs().edit().putInt(SCRIM, mode).apply();
    }

    public static int scrimColor() {
        int mode = scrimMode();
        return mode == 0 ? 0x00000000 : mode == 2 ? 0xA6000000 : 0x66000000;
    }

    public static int widthMode() {
        int mode = prefs().getInt(WIDTH, 1);
        return mode >= 0 && mode <= 2 ? mode : 1;
    }

    public static void setWidthMode(int mode) {
        if (mode >= 0 && mode <= 2) prefs().edit().putInt(WIDTH, mode).apply();
    }

    public static int preferredWidthDp() {
        int mode = widthMode();
        return mode == 0 ? 280 : mode == 2 ? 380 : 320;
    }

    public static int cornersMode() {
        int mode = prefs().getInt(CORNERS, 1);
        return mode >= 0 && mode <= 2 ? mode : 1;
    }

    public static void setCornersMode(int mode) {
        if (mode >= 0 && mode <= 2) prefs().edit().putInt(CORNERS, mode).apply();
    }

    public static int cornerRadiusDp() {
        int mode = cornersMode();
        return mode == 0 ? 0 : mode == 2 ? 36 : 24;
    }

    public static boolean unreadBadges() { return prefs().getBoolean(UNREAD_BADGES, true); }
    public static void setUnreadBadges(boolean value) { prefs().edit().putBoolean(UNREAD_BADGES, value).apply(); }
    public static boolean muteIndicator() { return prefs().getBoolean(MUTE_INDICATOR, true); }
    public static void setMuteIndicator(boolean value) { prefs().edit().putBoolean(MUTE_INDICATOR, value).apply(); }
    public static boolean draftIndicator() { return prefs().getBoolean(DRAFT_INDICATOR, true); }
    public static void setDraftIndicator(boolean value) { prefs().edit().putBoolean(DRAFT_INDICATOR, value).apply(); }

    public static boolean edgeGesture() {
        return prefs().getBoolean(EDGE, false);
    }

    public static void setEdgeGesture(boolean value) {
        prefs().edit().putBoolean(EDGE, value).apply();
    }

    public static void reset() {
        prefs().edit().remove(ORDER).remove(HIDDEN).remove(JOINS).remove(SHOWN).remove(CAPTIONS)
                .remove(SIDE).remove(EDGE).remove(PROFILE_SIDE).remove(COMPACT_PROFILE).remove(PROFILE_SURFACE).remove(CELL_SURFACES).remove(TALL_CELLS).remove(SCRIM).remove(WIDTH).remove(CORNERS)
                .remove(UNREAD_BADGES).remove(MUTE_INDICATOR).remove(DRAFT_INDICATOR).apply();
    }
}
