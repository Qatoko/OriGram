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
                if (k < 2) assertSame(source, result);
                else assertNotSame(source, result);
            }
        }
    }
}
