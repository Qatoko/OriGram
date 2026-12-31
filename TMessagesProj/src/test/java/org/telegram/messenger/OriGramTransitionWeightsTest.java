package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramTransitionWeightsTest {
    @Test public void zeroWeightsAreNeverSelected() {
        int[] weights = {0, 2, 0, 3, 0};
        assertEquals(5, OriGramTransitionWeights.total(weights));
        for (int i = 0; i < 5; i++) assertEquals(i < 2 ? 1 : 3, OriGramTransitionWeights.pick(weights, i));
    }

    @Test public void emptyPoolUsesTelegram() {
        int[] weights = {0, 0, 0, 0, 0};
        assertEquals(0, OriGramTransitionWeights.pick(weights, 0));
        assertEquals(100f, OriGramTransitionWeights.probability(weights, 0, 0), 0f);
        assertEquals(0f, OriGramTransitionWeights.probability(weights, 2, 0), 0f);
    }

    @Test public void candidateProbabilityAndBounds() {
        int[] weights = {10, 30, 0};
        assertEquals(50f, OriGramTransitionWeights.probability(weights, 0, 30), .001f);
        assertEquals(100, OriGramTransitionWeights.total(new int[]{-20, 200}));
    }
}
