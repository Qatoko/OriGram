package org.telegram.ui.Components;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.Assert.*;

public class OriGramAttachmentOrderTest {
    @Test public void stableMoveAndMembership() {
        ArrayList<String> original = new ArrayList<>(Arrays.asList("a", "b", "c", "d"));
        ArrayList<String> items = new ArrayList<>(original);
        assertTrue(OriGramAttachmentOrder.move(items, 0, 2));
        assertEquals(Arrays.asList("b", "c", "a", "d"), items);
        assertTrue(OriGramAttachmentOrder.move(items, 3, 0));
        assertEquals(Arrays.asList("d", "b", "c", "a"), items);
        assertTrue(OriGramAttachmentOrder.isPermutation(original, items));
        assertFalse(OriGramAttachmentOrder.move(items, -1, 0));
        assertFalse(OriGramAttachmentOrder.move(items, 0, 4));
        assertFalse(OriGramAttachmentOrder.move(items, 0, 0));
        assertFalse(OriGramAttachmentOrder.isPermutation(original, Arrays.asList("a", "b", "c", "x")));
        assertFalse(OriGramAttachmentOrder.isPermutation(original, Arrays.asList("a", "a", "c", "d")));
        assertFalse(OriGramAttachmentOrder.isPermutation(original, Arrays.asList("a", "b", "c")));
    }
}
