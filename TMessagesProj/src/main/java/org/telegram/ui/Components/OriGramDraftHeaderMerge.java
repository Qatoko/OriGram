package org.telegram.ui.Components;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/** Merge an asynchronous ordered disk header snapshot with live UI ownership. */
final class OriGramDraftHeaderMerge {
    private OriGramDraftHeaderMerge() {}

    static <H, D> ArrayList<D> merge(List<H> disk, ToLongFunction<H> headerId,
            List<D> live, ToLongFunction<D> draftId, Set<Long> knownAtStart,
            Set<Long> opened, Function<H, D> create) {
        LinkedHashMap<Long, D> remaining = new LinkedHashMap<>();
        if (live != null) {
            for (D draft : live) {
                long id = draftId.applyAsLong(draft);
                if (!opened.contains(id)) remaining.put(id, draft);
            }
        }
        ArrayList<D> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (H header : disk) {
            long id = headerId.applyAsLong(header);
            if (!seen.add(id) || opened.contains(id)) continue;
            D draft = remaining.remove(id);
            if (draft != null) {
                result.add(draft); // newest UI state wins; disk determines position
            } else if (!knownAtStart.contains(id)) {
                D restored = create.apply(header);
                if (restored != null) result.add(restored);
            }
            // Known at the start but absent now: deliberately consumed or
            // removed while the query was in flight. Never resurrect it.
        }
        result.addAll(remaining.values());
        return result;
    }
}
