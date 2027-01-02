package org.telegram.ui.iv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Stable media order, independent of the order in which the user selected the tiles. */
public final class ArticleMediaOrder {
    private ArticleMediaOrder() {}

    public static <T> ArrayList<T> orderedSubset(List<T> original, List<T> selected) {
        if (selected == null || selected.isEmpty()) return null;
        final HashSet<T> keys = new HashSet<>(selected);
        if (keys.size() != selected.size() || keys.contains(null)) return null;
        final ArrayList<T> result = new ArrayList<>(selected.size());
        for (T item : original) {
            if (keys.contains(item)) result.add(item);
        }
        return result.size() == keys.size() ? result : null;
    }

    public static <T> ArrayList<T> reorder(List<T> original, List<T> selected, T anchor, int targetIndex) {
        final ArrayList<T> moving = orderedSubset(original, selected);
        if (moving == null || !moving.contains(anchor) || targetIndex < 0 || targetIndex >= original.size()) return null;
        final T target = original.get(targetIndex);
        if (moving.contains(target)) return null;
        final ArrayList<T> result = new ArrayList<>(original);
        result.removeAll(moving);
        final int insertion = result.indexOf(target) + (original.indexOf(anchor) < targetIndex ? 1 : 0);
        result.addAll(insertion, moving);
        return result.equals(original) ? null : result;
    }
}
