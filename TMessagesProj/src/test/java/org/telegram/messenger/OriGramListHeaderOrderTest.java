package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramListHeaderOrderTest {
    @Test public void defaultsAndCorruptStorage() {
        assertArrayEquals(new int[]{0, 1, 2}, OriGramListHeaderOrder.parse(""));
        assertArrayEquals(new int[]{2, 0, 1}, OriGramListHeaderOrder.parse("2,2,x,9,0"));
        assertArrayEquals(new int[]{0, 1, 2}, OriGramListHeaderOrder.parse(null));
    }

    @Test public void moveAndPersist() {
        int[] order = OriGramListHeaderOrder.parse("");
        assertTrue(OriGramListHeaderOrder.move(order, 2, -1));
        assertTrue(OriGramListHeaderOrder.move(order, 2, -1));
        assertFalse(OriGramListHeaderOrder.move(order, 2, -1));
        assertArrayEquals(new int[]{2, 0, 1}, OriGramListHeaderOrder.parse(OriGramListHeaderOrder.encode(order)));
        assertFalse(OriGramListHeaderOrder.move(order, 3, 1));
        assertFalse(OriGramListHeaderOrder.move(order, 0, 0));
    }
}
