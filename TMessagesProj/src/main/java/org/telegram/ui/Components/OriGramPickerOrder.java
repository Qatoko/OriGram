package org.telegram.ui.Components;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.telegram.messenger.MessagesController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

/** Presentation order only: never changes the underlying files or server playlists. */
final class OriGramPickerOrder {
    private static final String PREFIX = "origram_picker_order_";
    private OriGramPickerOrder() {}

    private static SharedPreferences prefs() {
        return MessagesController.getGlobalMainSettings();
    }

    private static ArrayList<String> read(String scope) {
        ArrayList<String> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs().getString(PREFIX + scope, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String key = array.optString(i);
                if (!key.isEmpty()) result.add(key);
            }
        } catch (Exception ignored) {
            // A malformed or obsolete preference must not prevent opening the picker.
        }
        return result;
    }

    static <T> void apply(String scope, List<T> items, Function<T, String> key) {
        ArrayList<String> order = read(scope);
        if (order.isEmpty()) return;
        HashMap<String, Integer> ranks = new HashMap<>();
        for (int i = 0; i < order.size(); i++) ranks.put(order.get(i), i);
        items.sort((a, b) -> Integer.compare(
                ranks.getOrDefault(key.apply(a), Integer.MAX_VALUE),
                ranks.getOrDefault(key.apply(b), Integer.MAX_VALUE)));
    }

    static <T> void save(String scope, List<T> items, Function<T, String> key) {
        // Keep unavailable entries in their old slots, e.g. removable storage.
        ArrayList<String> visible = new ArrayList<>();
        HashSet<String> visibleKeys = new HashSet<>();
        for (T item : items) {
            String id = key.apply(item);
            if (id != null && !id.isEmpty() && visibleKeys.add(id)) visible.add(id);
        }
        JSONArray result = new JSONArray();
        HashSet<String> added = new HashSet<>();
        int next = 0;
        for (String id : read(scope)) {
            if (visibleKeys.contains(id)) {
                if (next >= visible.size()) continue;
                id = visible.get(next++);
            }
            if (added.add(id)) result.put(id);
        }
        while (next < visible.size()) {
            String id = visible.get(next++);
            if (added.add(id)) result.put(id);
        }
        prefs().edit().putString(PREFIX + scope, result.toString()).apply();
    }

    /** Replace only the matching slots; filtered-out items keep their positions. */
    static <T> boolean replaceSubset(List<T> full, List<T> reordered) {
        HashSet<T> keys = new HashSet<>(reordered);
        if (keys.size() != reordered.size()) return false;
        HashSet<T> remaining = new HashSet<>(keys);
        for (T item : full) {
            if (keys.contains(item) && !remaining.remove(item)) return false;
        }
        if (!remaining.isEmpty()) return false;
        int next = 0;
        for (int i = 0; i < full.size(); i++) {
            if (keys.contains(full.get(i))) full.set(i, reordered.get(next++));
        }
        return true;
    }

    static void reset(String scope) {
        prefs().edit().remove(PREFIX + scope).apply();
    }
}
