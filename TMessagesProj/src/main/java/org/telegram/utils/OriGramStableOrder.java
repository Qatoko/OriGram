package org.telegram.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

/** Stable, storage-independent ordering for lists that can be partially visible. */
public final class OriGramStableOrder {
    private OriGramStableOrder() {}

    private static ArrayList<String> uniqueKeys(List<String> keys) {
        ArrayList<String> result = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        for (String key : keys) {
            if (key != null && !key.isEmpty() && seen.add(key)) result.add(key);
        }
        return result;
    }

    /** Unknown entries retain their natural relative order, after saved entries. */
    public static <T> void apply(List<String> saved, List<T> items, Function<T, String> key) {
        if (saved.isEmpty()) return;
        HashMap<String, Integer> ranks = new HashMap<>();
        for (String id : uniqueKeys(saved)) ranks.put(id, ranks.size());
        items.sort((a, b) -> Integer.compare(
                ranks.getOrDefault(key.apply(a), Integer.MAX_VALUE),
                ranks.getOrDefault(key.apply(b), Integer.MAX_VALUE)));
    }

    /** Preserve unavailable entries, replacing visible slots and appending new entries. */
    public static <T> ArrayList<String> merge(List<String> saved, List<T> items, Function<T, String> key) {
        ArrayList<String> current = new ArrayList<>();
        for (T item : items) current.add(key.apply(item));
        ArrayList<String> visible = uniqueKeys(current);
        HashSet<String> visibleKeys = new HashSet<>(visible);
        ArrayList<String> merged = new ArrayList<>();
        int next = 0;
        for (String id : uniqueKeys(saved)) {
            merged.add(visibleKeys.contains(id) ? visible.get(next++) : id);
        }
        while (next < visible.size()) merged.add(visible.get(next++));
        return merged;
    }

    /** Replace only matching slots; reject stale or ambiguous input before mutating. */
    public static <T> boolean replaceSubset(List<T> full, List<T> reordered) {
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
}
