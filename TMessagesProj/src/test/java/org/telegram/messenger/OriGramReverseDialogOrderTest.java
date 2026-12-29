package org.telegram.messenger;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class OriGramReverseDialogOrderTest {
    @Test public void pinnedMoveToBottomWithoutMovingArchive() {
        ArrayList<String> original = new ArrayList<>(Arrays.asList("archive", "pin1", "promo", "pin2", "new", "old"));
        ArrayList<String> result = OriGramReverseDialogOrder.reverse(original, d -> d.equals("archive") || d.equals("promo"));
        assertEquals(Arrays.asList("archive", "old", "promo", "new", "pin2", "pin1"), result);
        assertEquals(Arrays.asList("archive", "pin1", "promo", "pin2", "new", "old"), original);
    }

    @Test public void hiddenNewestAndServiceRowsAreSkipped() {
        ArrayList<String> original = new ArrayList<>(Arrays.asList("archive", "hidden", "new", "old", "promo"));
        ArrayList<String> shown = new ArrayList<>(Arrays.asList("archive", "old", "new", "promo"));
        assertEquals(2, OriGramReverseDialogOrder.newestPosition(original,
                d -> d.equals("archive") || d.equals("promo"), shown::indexOf));
        assertFalse(OriGramReverseDialogOrder.isNearOldest(original, 1,
                d -> d.equals("archive") || d.equals("promo"), d -> d.equals("promo")));
        assertTrue(OriGramReverseDialogOrder.isNearOldest(original, 1,
                d -> d.equals("archive") || d.equals("promo"), d -> d.equals("old")));
    }

    @Test public void allSpecialRowMasks() {
        for (int n = 0; n <= 12; n++) {
            for (int mask = 0; mask < (1 << n); mask++) {
                final int fixedMask = mask;
                ArrayList<Integer> source = new ArrayList<>();
                ArrayList<Integer> movable = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    source.add(i);
                    if ((fixedMask & (1 << i)) == 0) movable.add(i);
                }
                ArrayList<Integer> original = new ArrayList<>(source);
                ArrayList<Integer> result = OriGramReverseDialogOrder.reverse(source, i -> (fixedMask & (1 << i)) != 0);
                Collections.reverse(movable);
                int k = 0;
                for (int i = 0; i < n; i++) {
                    int expected = (fixedMask & (1 << i)) != 0 ? i : movable.get(k++);
                    assertEquals(expected, result.get(i).intValue());
                }
                assertEquals(original, source);
                assertEquals(original, OriGramReverseDialogOrder.reverse(result, i -> (fixedMask & (1 << i)) != 0));
                for (int window = 0; window <= 4; window++) {
                    for (int i = 0; i < n; i++) {
                        final int id = i;
                        int index = movable.indexOf(id);
                        // movable is in reverse order here: first entries are oldest.
                        boolean expectedNear = index >= 0 && index < window;
                        assertEquals(expectedNear, OriGramReverseDialogOrder.isNearOldest(source, window,
                                v -> (fixedMask & (1 << v)) != 0, v -> v == id));
                    }
                }
                int newest = OriGramReverseDialogOrder.newestPosition(source,
                        v -> (fixedMask & (1 << v)) != 0, result::indexOf);
                assertEquals(movable.isEmpty() ? -1 : result.indexOf(movable.get(movable.size() - 1)), newest);
                if (k < 2) assertSame(source, result);
                else assertNotSame(source, result);
            }
        }
    }
}
