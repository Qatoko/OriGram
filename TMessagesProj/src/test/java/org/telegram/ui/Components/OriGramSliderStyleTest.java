package org.telegram.ui.Components;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OriGramSliderStyleTest {
    @Test public void endpointsAndFixedRange() {
        assertEquals(0f, OriGramSliderStyle.fraction(12, 32, 12), 0f);
        assertEquals(1f, OriGramSliderStyle.fraction(12, 32, 32), 0f);
        assertEquals(0f, OriGramSliderStyle.fraction(5, 5, 5), 0f);
        assertEquals(5, OriGramSliderStyle.valueAt(5, 5, 1f));
        assertEquals(12, OriGramSliderStyle.valueAt(12, 32, -1f));
        assertEquals(32, OriGramSliderStyle.valueAt(12, 32, 2f));
    }

    @Test public void stepArrowsAtRangeEdges() {
        assertFalse(OriGramSliderStyle.canStep(0, 100, 0, -1));
        assertTrue(OriGramSliderStyle.canStep(0, 100, 0, 1));
        assertTrue(OriGramSliderStyle.canStep(0, 100, 50, -1));
        assertTrue(OriGramSliderStyle.canStep(0, 100, 50, 1));
        assertTrue(OriGramSliderStyle.canStep(0, 100, 100, -1));
        assertFalse(OriGramSliderStyle.canStep(0, 100, 100, 1));
        assertFalse(OriGramSliderStyle.canStep(12, 32, 12, -1));
        assertFalse(OriGramSliderStyle.canStep(12, 32, 32, 1));
        assertFalse(OriGramSliderStyle.canStep(5, 5, 5, -1));
        assertFalse(OriGramSliderStyle.canStep(5, 5, 5, 1));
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

    @Test public void indicatorFadesOnlyAtTheFirstStep() {
        assertEquals(0f, OriGramSliderStyle.indicatorProgress(0, 100, 0f), 0f);
        assertEquals(.5f, OriGramSliderStyle.indicatorProgress(0, 100, .005f), .00001f);
        assertEquals(1f, OriGramSliderStyle.indicatorProgress(0, 100, .01f), .00001f);
        assertEquals(1f, OriGramSliderStyle.indicatorProgress(12, 32, .05f), .00001f);
        assertEquals(.5f, OriGramSliderStyle.indicatorProgress(12, 32, .025f), .00001f);
        assertEquals(0f, OriGramSliderStyle.indicatorProgress(5, 5, 1f), 0f);
        assertEquals(0f, OriGramSliderStyle.indicatorProgress(0, 100, Float.NaN), 0f);
        assertEquals(0f, OriGramSliderStyle.indicatorProgress(0, 100, -1f), 0f);
        assertEquals(1f, OriGramSliderStyle.indicatorProgress(0, 100, 2f), 0f);
    }

    @Test public void relativeMovementDoesNotJumpAndKeepsSubstepTravel() {
        float p = OriGramSliderStyle.fraction(0, 100, 35);
        assertEquals(35, OriGramSliderStyle.valueAt(0, 100, OriGramSliderStyle.relativeFraction(p, 0, 200)));
        for (int i = 0; i < 10; i++) p = OriGramSliderStyle.relativeFraction(p, .2f, 200);
        assertEquals(36, OriGramSliderStyle.valueAt(0, 100, p));
        assertEquals(61, OriGramSliderStyle.valueAt(0, 100, OriGramSliderStyle.relativeFraction(p, 50, 200)));
    }

    @Test public void relativeEndpointsReverseImmediatelyAfterOvershoot() {
        float p = OriGramSliderStyle.relativeFraction(.8f, 1000, 200);
        assertEquals(1f, p, 0f);
        assertEquals(.95f, OriGramSliderStyle.relativeFraction(p, -10, 200), .00001f);
        p = OriGramSliderStyle.relativeFraction(.2f, -1000, 200);
        assertEquals(0f, p, 0f);
        assertEquals(.05f, OriGramSliderStyle.relativeFraction(p, 10, 200), .00001f);
        assertEquals(.4f, OriGramSliderStyle.relativeFraction(.4f, 10, 0), 0f);
        assertEquals(.4f, OriGramSliderStyle.relativeFraction(.4f, Float.NaN, 200), 0f);
    }

    @Test public void roundingAndWideRange() {
        assertEquals(15, OriGramSliderStyle.valueAt(10, 20, .5f));
        assertEquals(0, OriGramSliderStyle.valueAt(Integer.MIN_VALUE, Integer.MAX_VALUE, .5f));
        assertEquals(1f, OriGramSliderStyle.fraction(Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE), 0f);
        assertEquals(10, OriGramSliderStyle.valueAt(10, 20, Float.NaN));
    }
}
