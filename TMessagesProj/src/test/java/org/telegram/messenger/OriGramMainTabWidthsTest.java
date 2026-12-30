package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramMainTabWidthsTest {
    @Test public void fitsWithoutChangingPreferredWidths() {
        float[] widths = {40, 0, 68};
        OriGramMainTabWidths.compress(widths, widths.length, 120, 32);
        assertArrayEquals(new float[]{40, 0, 68}, widths, .001f);
    }

    @Test public void crowdedTabsRetainIconSpaceAndHiddenSlots() {
        float[] widths = {32, 0, 120, 32, 100, 40, 48, 80};
        OriGramMainTabWidths.compress(widths, widths.length, 280, 32);
        float total = 0;
        for (int i = 0; i < widths.length; i++) {
            if (i == 1) assertEquals(0f, widths[i], .001f);
            else assertTrue(widths[i] >= 32f);
            total += widths[i];
        }
        assertEquals(280f, total, .001f);
        assertTrue(widths[2] > widths[0]);
    }

    @Test public void extremelyNarrowHostSharesRemainingWidthEqually() {
        float[] widths = {32, 0, 96, 80};
        OriGramMainTabWidths.compress(widths, widths.length, 45, 32);
        assertArrayEquals(new float[]{15, 0, 15, 15}, widths, .001f);
    }

    @Test public void zeroSpaceAndUnusedArrayTailAreSafe() {
        float[] widths = {32, 0, 56, 90};
        OriGramMainTabWidths.compress(widths, 3, 0, 32);
        assertArrayEquals(new float[]{0, 0, 0, 90}, widths, .001f);
        OriGramMainTabWidths.compress(widths, 3, 100, 32);
        assertArrayEquals(new float[]{0, 0, 0, 90}, widths, .001f);
    }
}
