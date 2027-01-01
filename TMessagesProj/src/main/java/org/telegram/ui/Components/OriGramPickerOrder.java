package org.telegram.ui.Components;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.telegram.messenger.MessagesController;
import org.telegram.utils.OriGramStableOrder;

import java.util.ArrayList;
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
        OriGramStableOrder.apply(read(scope), items, key);
    }

    static <T> void save(String scope, List<T> items, Function<T, String> key) {
        JSONArray result = new JSONArray();
        for (String id : OriGramStableOrder.merge(read(scope), items, key)) result.put(id);
        prefs().edit().putString(PREFIX + scope, result.toString()).apply();
    }

    static void reset(String scope) {
        prefs().edit().remove(PREFIX + scope).apply();
    }
}
