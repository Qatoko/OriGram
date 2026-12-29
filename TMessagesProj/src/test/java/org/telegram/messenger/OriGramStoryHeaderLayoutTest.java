package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramStoryHeaderLayoutTest {
    @Test public void fitsBesideMenu() {
        assertEquals(278f, OriGramStoryHeaderLayout.rightStart(400, 48, 52, 72, 100, 22), 0.01f);
        assertEquals(246f, OriGramStoryHeaderLayout.rightStart(400, 80, 52, 72, 100, 22), 0.01f);
    }

    @Test public void fallsBackWhenNarrowOrEmpty() {
        assertEquals(-1f, OriGramStoryHeaderLayout.rightStart(320, 144, 60, 72, 100, 22), 0.01f);
        assertEquals(-1f, OriGramStoryHeaderLayout.rightStart(400, 48, 0, 72, 100, 22), 0.01f);
    }

    @Test public void centersInsideAvailableSpace() {
        assertEquals(160f, OriGramStoryHeaderLayout.centeredTitle(400, 80, 72, 270), 0.01f);
        assertEquals(120f, OriGramStoryHeaderLayout.centeredTitle(400, 80, 72, 200), 0.01f);
        assertEquals(72f, OriGramStoryHeaderLayout.centeredTitle(240, 160, 72, 200), 0.01f);
    }
}
