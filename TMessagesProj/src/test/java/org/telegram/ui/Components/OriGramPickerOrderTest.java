package org.telegram.ui.Components;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.Assert.*;

public class OriGramPickerOrderTest {
    @Test public void filteredOrderPreservesHiddenSlots() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "hidden", "b", "other", "c"));
        assertTrue(OriGramPickerOrder.replaceSubset(full, Arrays.asList("c", "a", "b")));
        assertEquals(Arrays.asList("c", "hidden", "a", "other", "b"), full);
    }

    @Test public void staleRowsDoNotMutateSource() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "b"));
        assertFalse(OriGramPickerOrder.replaceSubset(full, Arrays.asList("a", "missing")));
        assertEquals(Arrays.asList("a", "b"), full);
    }

    @Test public void duplicateRowsDoNotMutateSource() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "a", "c"));
        assertFalse(OriGramPickerOrder.replaceSubset(full, Arrays.asList("a", "b")));
        assertFalse(OriGramPickerOrder.replaceSubset(full, Arrays.asList("a", "a")));
        assertEquals(Arrays.asList("a", "a", "c"), full);
    }
}
