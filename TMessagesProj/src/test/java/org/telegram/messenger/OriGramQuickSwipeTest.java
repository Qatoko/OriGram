package org.telegram.messenger;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramQuickSwipeTest {
    @Test public void recognizesOnlyIntentionalHorizontalMotion() {
        assertEquals(OriGramQuickSwipe.WAIT, OriGramQuickSwipe.classify(8, 1, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.classify(-24, 5, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.PREVIOUS, OriGramQuickSwipe.classify(24, 5, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classify(10, 24, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classify(24, 1, 12, 500, 500));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, -47, 0, 48));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, 60, 0, 48));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, -60, 40, 48));
        assertTrue(OriGramQuickSwipe.shouldCommit(1, -60, 5, 48));
        assertTrue(OriGramQuickSwipe.shouldCommit(-1, 60, 5, 48));
    }

    @Test public void headerDirectionsCanBeDisabledIndependently() {
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.classifyHeader(-24, 2, 12, 50, 500, true, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(-24, 2, 12, 50, 500, false, true));
        assertEquals(OriGramQuickSwipe.DOWN, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, false, true));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, true, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, false, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 500, 500, true, true));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, -24, 12, 50, 500, true, true));
        assertEquals(OriGramQuickSwipe.WAIT, OriGramQuickSwipe.classifyHeader(3, 5, 12, 50, 500, true, true));
    }

    @Test public void keepsOrderSkipsIneligibleAndNeverWraps() {
        List<Integer> order = Arrays.asList(10, 20, 30, 40, 50);
        assertEquals(Integer.valueOf(40), OriGramQuickSwipe.neighbor(order, i -> i == 20, i -> i != 30, 1));
        assertEquals(Integer.valueOf(20), OriGramQuickSwipe.neighbor(order, i -> i == 40, i -> i != 30, -1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 10, i -> true, -1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 50, i -> true, 1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 99, i -> true, 1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 20, i -> false, 1));
    }
}
