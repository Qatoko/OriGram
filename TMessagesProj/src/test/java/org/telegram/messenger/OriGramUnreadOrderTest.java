package org.telegram.messenger;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.Assert.*;

public class OriGramUnreadOrderTest {
    @Test public void reverseModeIsDistinctFromUnreadPartition() {
        assertEquals(3, OriGramUnreadOrder.normalize(OriGramUnreadOrder.REVERSED));
        assertEquals(0, OriGramUnreadOrder.normalize(-1));
        assertEquals(0, OriGramUnreadOrder.normalize(4));
        ArrayList<String> original = new ArrayList<>(Arrays.asList("pinned", "read", "unread"));
        assertSame(original, OriGramUnreadOrder.partition(original, OriGramUnreadOrder.REVERSED,
                d -> { throw new AssertionError("Reverse must not run unread partition"); }));
    }

    @Test public void independentReverseAndPriorityPreserveFixedSlots() {
        ArrayList<String> original = new ArrayList<>(Arrays.asList("archive", "pin1", "pin2", "promo", "new", "unread", "muted", "old"));
        java.util.function.Predicate<String> fixed = s -> s.equals("archive") || s.equals("promo");
        java.util.function.Predicate<String> pinned = s -> s.startsWith("pin");
        java.util.function.Predicate<String> unread = s -> s.equals("unread");
        assertEquals(Arrays.asList("archive", "old", "muted", "promo", "unread", "new", "pin2", "pin1"),
                OriGramUnreadOrder.arrange(original, 0, true, fixed, pinned, unread));
        assertEquals(Arrays.asList("archive", "old", "muted", "promo", "new", "unread", "pin2", "pin1"),
                OriGramUnreadOrder.arrange(original, OriGramUnreadOrder.ABOVE_PINNED, true, fixed, pinned, unread));
        assertEquals(Arrays.asList("archive", "old", "muted", "promo", "new", "pin2", "pin1", "unread"),
                OriGramUnreadOrder.arrange(original, OriGramUnreadOrder.BELOW_PINNED, true, fixed, pinned, unread));
        assertEquals(Arrays.asList("archive", "old", "new", "promo", "pin2", "pin1", "muted", "unread"),
                OriGramUnreadOrder.arrange(original, OriGramUnreadOrder.BELOW_PINNED, true, fixed, pinned,
                        s -> s.equals("muted") || unread.test(s)));
        assertEquals(Arrays.asList("archive", "pin1", "pin2", "promo", "new", "unread", "muted", "old"), original);
    }

    @Test public void stableOrder() {
        ArrayList<String> original = new ArrayList<>(Arrays.asList("archive", "pin1", "pin2", "read1", "muted", "unread", "read2"));
        for (int mode = 1; mode <= 2; mode++) {
            final int m = mode;
            for (boolean onlyUnmuted : new boolean[]{false, true}) {
                ArrayList<String> sorted = OriGramUnreadOrder.partition(original, m, d ->
                        OriGramUnreadOrder.rank(m, d.equals("archive"), d.startsWith("pin"),
                                d.equals("unread") || !onlyUnmuted && d.equals("muted")));
                ArrayList<String> expected = new ArrayList<>();
                expected.add("archive");
                if (m == 1) expected.addAll(Arrays.asList("pin1", "pin2"));
                if (!onlyUnmuted) expected.add("muted");
                expected.add("unread");
                if (m == 2) expected.addAll(Arrays.asList("pin1", "pin2"));
                expected.add("read1");
                if (onlyUnmuted) expected.add("muted");
                expected.add("read2");
                assertEquals(expected, sorted);
            }
        }
        assertEquals(Arrays.asList("archive", "pin1", "pin2", "read1", "muted", "unread", "read2"), original);
        assertSame(original, OriGramUnreadOrder.partition(original, 0, d -> { throw new AssertionError(); }));
    }
}
