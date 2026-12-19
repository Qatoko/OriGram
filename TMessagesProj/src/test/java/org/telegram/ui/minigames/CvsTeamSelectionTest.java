package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsTeamSelectionTest {
    @Test public void orderAndLimit() {
        CvsTeamSelection s = new CvsTeamSelection(12, 6);
        for (int i : new int[]{9, 2, 8, 0, 3, 1}) assertTrue(s.toggle(i));
        assertTrue(s.full());
        assertFalse(s.toggle(4));
        assertEquals(9, s.at(0));
        assertEquals(2, s.at(1));
        assertTrue(s.toggle(2));
        assertEquals(8, s.at(1));
        assertEquals(-1, s.position(2));
        assertTrue(s.toggle(4));
        assertEquals(4, s.at(5));
        assertFalse(s.toggle(-1));
        assertFalse(s.toggle(12));
        assertTrue(s.full());
    }
}
