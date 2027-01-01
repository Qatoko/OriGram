package org.telegram.ui.Components;

import org.junit.Test;
import org.telegram.utils.OriGramStableOrder;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.Assert.*;

public class OriGramPickerOrderTest {
    @Test public void filteredOrderPreservesHiddenSlots() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "hidden", "b", "other", "c"));
        assertTrue(OriGramStableOrder.replaceSubset(full, Arrays.asList("c", "a", "b")));
        assertEquals(Arrays.asList("c", "hidden", "a", "other", "b"), full);
    }

    @Test public void staleRowsDoNotMutateSource() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "b"));
        assertFalse(OriGramStableOrder.replaceSubset(full, Arrays.asList("a", "missing")));
        assertEquals(Arrays.asList("a", "b"), full);
    }

    @Test public void duplicateRowsDoNotMutateSource() {
        ArrayList<String> full = new ArrayList<>(Arrays.asList("a", "a", "c"));
        assertFalse(OriGramStableOrder.replaceSubset(full, Arrays.asList("a", "b")));
        assertFalse(OriGramStableOrder.replaceSubset(full, Arrays.asList("a", "a")));
        assertEquals(Arrays.asList("a", "a", "c"), full);
    }

    @Test public void unknownItemsKeepDefaultRelativeOrder() {
        ArrayList<String> items = new ArrayList<>(Arrays.asList("new1", "b", "new2", "a"));
        OriGramStableOrder.apply(Arrays.asList("a", "missing", "b"), items, id -> id);
        assertEquals(Arrays.asList("a", "b", "new1", "new2"), items);
    }

    @Test public void unavailableItemsRemainInTheirSlots() {
        assertEquals(Arrays.asList("c", "hidden", "a", "b", "new"),
                OriGramStableOrder.merge(Arrays.asList("a", "hidden", "b", "c"),
                        Arrays.asList("c", "a", "b", "new"), id -> id));
    }

    @Test public void duplicateAndEmptyKeysAreIgnored() {
        assertEquals(Arrays.asList("b", "hidden", "a"),
                OriGramStableOrder.merge(Arrays.asList("a", "a", "", "hidden", "b"),
                        Arrays.asList("b", "b", null, "", "a"), id -> id));
    }

    @Test public void emptySavedOrderUsesVisibleOrder() {
        assertEquals(Arrays.asList("b", "a"),
                OriGramStableOrder.merge(java.util.Collections.emptyList(),
                        Arrays.asList("b", "a"), id -> id));
    }

    @Test public void duplicateSavedKeysKeepFirstRank() {
        ArrayList<String> items = new ArrayList<>(Arrays.asList("b", "a"));
        OriGramStableOrder.apply(Arrays.asList("a", "b", "a"), items, id -> id);
        assertEquals(Arrays.asList("a", "b"), items);
    }
}
