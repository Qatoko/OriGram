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
    private static final String PREFS = "origram_drawer", ORDER = "order", HIDDEN = "hidden";

    public enum Item {
        COMPOSE("compose", R.drawable.filled_fab_compose_32, R.string.NewMessageTitle),
        SAVED("saved", R.drawable.outline_saved_24, R.string.SavedMessages),
        ARCHIVE("archive", R.drawable.msg_archive, R.string.ArchivedChats),
        GROUP("group", R.drawable.outline_groups_24, R.string.NewGroup),
        CHANNEL("channel", R.drawable.msg_channel, R.string.NewChannel),
        CONTACTS("contacts", R.drawable.msg_contacts, R.string.Contacts),
        CALLS("calls", R.drawable.msg_calls, R.string.Calls),
        SETTINGS("settings", R.drawable.msg_settings_old, R.string.Settings),
        THEME("theme", R.drawable.menu_night_mode_24, R.string.SwitchThemeToNight);

        public final String key;
        private final int icon, label;
        Item(String key, int icon, int label) {
            this.key = key;
            this.icon = icon;
            this.label = label;
        }
        public int icon(boolean dark) {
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
        return result;
    }

    public static ArrayList<Item> visibleItems() {
        Set<String> hidden = prefs().getStringSet(HIDDEN, java.util.Collections.emptySet());
        ArrayList<Item> result = order();
        result.removeIf(item -> hidden.contains(item.key));
        return result;
    }

    public static boolean isVisible(Item item) {
        return !prefs().getStringSet(HIDDEN, java.util.Collections.emptySet()).contains(item.key);
    }

    public static void setVisible(Item item, boolean visible) {
        Set<String> hidden = new HashSet<>(prefs().getStringSet(HIDDEN, java.util.Collections.emptySet()));
        if (visible) hidden.remove(item.key);
        else hidden.add(item.key);
        prefs().edit().putStringSet(HIDDEN, hidden).apply();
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

    public static void reset() {
        prefs().edit().remove(ORDER).remove(HIDDEN).apply();
    }
}
