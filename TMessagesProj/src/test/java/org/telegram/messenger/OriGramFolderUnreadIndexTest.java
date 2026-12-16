package org.telegram.messenger;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class OriGramFolderUnreadIndexTest {
    @Test public void categoriesArchiveAndExplicitPeers() {
        OriGramFolderUnreadIndex i = new OriGramFolderUnreadIndex();
        i.put(1, 1, 1, false);
        i.put(2, 2, 2, false);
        i.put(-3, -3, 4, true);
        i.put(100, 1, 1, false);
        assertEquals(3, i.count(31 | 128, null, null));
        assertEquals(2, i.count(1, null, null));
        assertEquals(3, i.count(1 | 128, Arrays.asList(-3L), null));
        assertEquals(0, i.count(1, null, Arrays.asList(1L)));
        assertEquals(1, i.count(4, Arrays.asList(1L), Arrays.asList(1L)));
        i.remove(100);
        assertEquals(1, i.count(1, null, null));
        i.put(1, 1, 2, true);
        assertEquals(0, i.count(1, null, null));
        assertEquals(1, i.count(31 | 128, null, null));
        i.clear();
        assertEquals(0, i.count(31, null, null));
    }
}
