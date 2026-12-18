package org.telegram.ui.Components;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertEquals;

public class OriGramDraftHeaderMergeTest {
    private static Set<Long> ids(Long... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    private static long id(String value) {
        return Long.parseLong(value.split(":")[0]);
    }

    private static List<String> merge(List<Long> disk, List<String> live, Set<Long> known, Set<Long> opened) {
        return OriGramDraftHeaderMerge.merge(disk, Long::longValue, live,
                OriGramDraftHeaderMergeTest::id, known, opened, h -> h + ":disk");
    }

    @Test public void initialLoadRestoresDiskOrderBeforeNewDraft() {
        assertEquals(Arrays.asList("3:disk", "1:disk", "5:new"),
                merge(Arrays.asList(3L, 1L), Arrays.asList("5:new"), ids(), ids()));
    }

    @Test public void liveRevisionWinsAtOriginalPosition() {
        assertEquals(Arrays.asList("3:disk", "1:edited", "5:new"),
                merge(Arrays.asList(3L, 1L), Arrays.asList("1:edited", "5:new"), ids(1L), ids()));
    }

    @Test public void deletedWhileLoadingDoesNotReappear() {
        assertEquals(Collections.singletonList("3:disk"),
                merge(Arrays.asList(1L, 3L), null, ids(1L), ids()));
    }

    @Test public void restoredEditorDoesNotGetSecondBump() {
        assertEquals(Collections.singletonList("3:disk"),
                merge(Arrays.asList(1L, 3L), null, ids(), ids(1L)));
    }

    @Test public void editorConsumedDuringQueryDoesNotReappear() {
        assertEquals(Collections.emptyList(),
                merge(Collections.singletonList(1L), null, ids(1L), ids()));
    }

    @Test public void duplicateHeadersDoNotDuplicateBumps() {
        assertEquals(Collections.singletonList("1:edited"),
                merge(Arrays.asList(1L, 1L), Collections.singletonList("1:edited"), ids(1L), ids()));
    }
}
