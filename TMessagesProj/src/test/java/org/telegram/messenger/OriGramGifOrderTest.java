package org.telegram.messenger;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public class OriGramGifOrderTest {
    @Test public void repeatMovesToFrontWithoutDuplicate() {
        String order = OriGramGifOrder.touch("3,2,1", 2);
        assertEquals("2,3,1", order);
        assertEquals(order, OriGramGifOrder.touch(order, 2));
        assertEquals(Arrays.asList(2L, 3L, 1L, 4L),
                OriGramGifOrder.prioritize(Arrays.asList(1L, 2L, 3L, 4L, 2L), value -> value, order));
    }

    @Test public void cloudAndLocalShareOneOrder() {
        String order = OriGramGifOrder.touch(OriGramGifOrder.touch("", 10), 20);
        assertEquals(Arrays.asList(20L, 10L, 30L),
                OriGramGifOrder.prioritize(Arrays.asList(10L, 30L, 20L), value -> value, order));
        order = OriGramGifOrder.touch(order, 10);
        assertEquals(Arrays.asList(10L, 20L, 30L),
                OriGramGifOrder.prioritize(Arrays.asList(20L, 30L, 10L), value -> value, order));
    }

    @Test public void staleAndInvalidIdsDoNotCreateItems() {
        assertEquals("3,2", OriGramGifOrder.remove("3,2,2,0,x,1", 1));
        assertEquals(Arrays.asList(2L, 4L, 1L),
                OriGramGifOrder.prioritize(Arrays.asList(4L, 1L, 2L), value -> value, "9,2,2,0,bad"));
    }
}
