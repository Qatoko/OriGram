package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramSwipeCompletionTest {
    @Test public void tinyJitterDoesNotRepeatButShortReverseDoes() {
        OriGramSwipeCompletion swipe = new OriGramSwipeCompletion();
        assertFalse(swipe.update(49, 50, 2));
        assertTrue(swipe.update(50, 50, 2));
        for (int i = 0; i < 20; i++) {
            assertFalse(swipe.update(49.5f, 50, 2));
            assertTrue(swipe.isComplete());
            assertFalse(swipe.update(50, 50, 2));
        }
        for (int i = 0; i < 5; i++) {
            assertFalse(swipe.update(48, 50, 2));
            assertFalse(swipe.isComplete());
            assertTrue(swipe.update(50, 50, 2));
        }
        swipe.reset();
        assertTrue(swipe.update(50, 50, 2));
    }

    @Test public void physicalPixelScaleAndReleaseState() {
        OriGramSwipeCompletion swipe = new OriGramSwipeCompletion();
        assertTrue(swipe.update(150, 150, 6));
        assertFalse(swipe.update(145, 150, 6));
        assertTrue(swipe.isComplete());
        assertFalse(swipe.update(144, 150, 6));
        assertFalse(swipe.isComplete());
        assertTrue(swipe.update(150, 150, 6));
    }
}
