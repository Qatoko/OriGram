package org.telegram.messenger;

import org.junit.Test;
import java.util.Arrays;
import java.util.Random;
import static org.junit.Assert.*;

public class OriGramFolderLayoutTest {
    @Test public void fitsExactlyWithoutChangingSource() {
        int[] widths = {18, 30, 60, 82};
        int[] before = widths.clone();
        int[] padding = OriGramFolderLayout.fit(260, widths, 12, 44);
        assertNotNull(padding);
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            assertTrue(padding[i] >= 12);
            assertTrue(widths[i] + padding[i] >= 44);
            total += widths[i] + padding[i];
        }
        assertEquals(260, total);
        assertArrayEquals(before, widths);
        assertNull(OriGramFolderLayout.fit(253, widths, 12, 44));
    }

    @Test public void overflowAndExactBoundary() {
        Random random = new Random(20261215L);
        for (int density = 1; density <= 4; density++) {
            for (int n = 1; n <= 24; n++) {
                for (int iteration = 0; iteration < 50; iteration++) {
                    int[] widths = new int[n];
                    int pad = 12 * density;
                    int touch = 44 * density;
                    int min = 0;
                    for (int i = 0; i < n; i++) {
                        widths[i] = (16 + random.nextInt(140)) * density;
                        min += Math.max(widths[i] + pad, touch);
                    }
                    assertNull(OriGramFolderLayout.fit(min - 1, widths, pad, touch));
                    int available = min + random.nextInt(100);
                    int[] fitted = OriGramFolderLayout.fit(available, widths, pad, touch);
                    assertNotNull(fitted);
                    assertEquals(available, Arrays.stream(widths).sum() + Arrays.stream(fitted).sum());
                    int firstExtra = fitted[0] - Math.max(pad, touch - widths[0]);
                    for (int i = 0; i < n; i++) {
                        int extra = fitted[i] - Math.max(pad, touch - widths[i]);
                        assertTrue(extra >= 0);
                        assertTrue(Math.abs(extra - firstExtra) <= 1);
                    }
                }
            }
        }
        assertNull(OriGramFolderLayout.fit(100, new int[0], 12, 44));
        assertNull(OriGramFolderLayout.fit(-1, new int[]{20}, 12, 44));
        assertNull(OriGramFolderLayout.fit(100, new int[]{-1}, 12, 44));
        assertEquals(0, OriGramFolderLayout.normalize(-1));
        assertEquals(0, OriGramFolderLayout.normalize(3));
        assertEquals(1, OriGramFolderLayout.normalize(1));
        assertEquals(2, OriGramFolderLayout.normalize(2));
    }
}
