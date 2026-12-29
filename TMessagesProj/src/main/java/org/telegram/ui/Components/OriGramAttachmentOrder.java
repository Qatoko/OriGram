package org.telegram.ui.Components;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.ToIntFunction;

/** Selection order only; never edits attachment objects or file contents. */
final class OriGramAttachmentOrder {
    private OriGramAttachmentOrder() {}

    static <T> boolean move(ArrayList<T> items, int from, int to) {
        if (from < 0 || from >= items.size() || to < 0 || to >= items.size() || from == to) return false;
        items.add(to, items.remove(from));
        return true;
    }

    static <T> boolean canMoveWithinGroup(List<T> items, int from, int to, ToIntFunction<T> group) {
        if (from < 0 || from >= items.size() || to < 0 || to >= items.size() || from == to) return false;
        int expected = group.applyAsInt(items.get(from));
        for (int i = Math.min(from, to); i <= Math.max(from, to); i++) {
            if (group.applyAsInt(items.get(i)) != expected) return false;
        }
        return true;
    }

    static <T> boolean canReverseWithinGroups(List<T> items, ToIntFunction<T> group) {
        for (int i = 1; i < items.size(); i++) {
            if (group.applyAsInt(items.get(i - 1)) == group.applyAsInt(items.get(i))) return true;
        }
        return false;
    }

    /** Reverse each contiguous send group independently, preserving its original slots. */
    static <T> boolean reverseWithinGroups(ArrayList<T> items, ToIntFunction<T> group) {
        boolean changed = false;
        int start = 0;
        while (start < items.size()) {
            int type = group.applyAsInt(items.get(start));
            int end = start + 1;
            while (end < items.size() && group.applyAsInt(items.get(end)) == type) end++;
            if (end - start > 1) {
                java.util.Collections.reverse(items.subList(start, end));
                changed = true;
            }
            start = end;
        }
        return changed;
    }

    static <T> boolean isGroupedPermutation(List<T> before, List<T> after, ToIntFunction<T> group) {
        if (!isPermutation(before, after)) return false;
        for (int i = 0; i < before.size(); i++) {
            if (group.applyAsInt(before.get(i)) != group.applyAsInt(after.get(i))) return false;
        }
        return true;
    }

    static <T> boolean isPermutation(List<T> before, List<T> after) {
        return before.size() == after.size() && new HashSet<>(before).size() == before.size()
                && new HashSet<>(after).size() == after.size() && new HashSet<>(before).equals(new HashSet<>(after));
    }
}
