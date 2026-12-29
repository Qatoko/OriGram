package org.telegram.ui.Components;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Selection order only; never edits attachment objects or file contents. */
final class OriGramAttachmentOrder {
    private OriGramAttachmentOrder() {}

    static <T> boolean move(ArrayList<T> items, int from, int to) {
        if (from < 0 || from >= items.size() || to < 0 || to >= items.size() || from == to) return false;
        items.add(to, items.remove(from));
        return true;
    }

    static <T> boolean isPermutation(List<T> before, List<T> after) {
        return before.size() == after.size() && new HashSet<>(before).size() == before.size()
                && new HashSet<>(after).size() == after.size() && new HashSet<>(before).equals(new HashSet<>(after));
    }
}
