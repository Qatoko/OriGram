package org.telegram.ui.Components;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class OriGramSliderStyleTest {
    @Test public void endpointsAndFixedRange() {
        assertEquals(0f, OriGramSliderStyle.fraction(12, 32, 12), 0f);
        assertEquals(1f, OriGramSliderStyle.fraction(12, 32, 32), 0f);
        assertEquals(0f, OriGramSliderStyle.fraction(5, 5, 5), 0f);
        assertEquals(5, OriGramSliderStyle.valueAt(5, 5, 1f));
        assertEquals(12, OriGramSliderStyle.valueAt(12, 32, -1f));
        assertEquals(32, OriGramSliderStyle.valueAt(12, 32, 2f));
    }

    @Test public void roundTripForTypicalSettings() {
        int[][] ranges = {{0, 100}, {12, 32}, {50, 100}, {-50, 50}, {0, 1}, {0, 7}};
        for (int[] range : ranges) {
            for (int value = range[0]; value <= range[1]; value++) {
                assertEquals(value, OriGramSliderStyle.valueAt(range[0], range[1],
                        OriGramSliderStyle.fraction(range[0], range[1], value)));
            }
        }
    }

    @Test public void roundingAndWideRange() {
        assertEquals(15, OriGramSliderStyle.valueAt(10, 20, .5f));
        assertEquals(0, OriGramSliderStyle.valueAt(Integer.MIN_VALUE, Integer.MAX_VALUE, .5f));
        assertEquals(1f, OriGramSliderStyle.fraction(Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE), 0f);
        assertEquals(10, OriGramSliderStyle.valueAt(10, 20, Float.NaN));
    }
}
