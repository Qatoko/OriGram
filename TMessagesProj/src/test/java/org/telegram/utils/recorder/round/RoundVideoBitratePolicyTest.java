package org.telegram.utils.recorder.round;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RoundVideoBitratePolicyTest {
    @Test
    public void dualCameraKeepsAdaptiveModeAndScalesFixedRates() {
        assertEquals(RoundVideoBitratePolicy.ADAPTIVE, RoundVideoBitratePolicy.forFrame(RoundVideoBitratePolicy.ADAPTIVE, true));
        assertEquals(1_500_000, RoundVideoBitratePolicy.forFrame(1_000_000, true));
        assertEquals(1_000_000, RoundVideoBitratePolicy.forFrame(1_000_000, false));
    }

    @Test
    public void shortRecordingStartsAtMaximumQuality() {
        assertEquals(2_000_000, RoundVideoBitratePolicy.target(0, 0, 60_000));
    }

    @Test
    public void minuteFitsPayloadBudgetWithNominalEncoder() {
        long bytes = 0;
        for (long ms = 0; ms < 60_000; ms += 1000) {
            int target = RoundVideoBitratePolicy.target(ms, bytes, 60_000);
            bytes += target / 8;
        }
        assertTrue(bytes + 480_000 + 650_000 <= RoundVideoBitratePolicy.FILE_LIMIT_BYTES);
    }

    @Test
    public void actualBytesFromEarlierSegmentsReduceTarget() {
        assertTrue(RoundVideoBitratePolicy.target(30_000, 7_000_000, 60_000)
                < RoundVideoBitratePolicy.target(30_000, 4_000_000, 60_000));
    }

    @Test
    public void exhaustedBudgetStaysPositiveAndFallbackIsConservative() {
        assertEquals(350_000, RoundVideoBitratePolicy.target(59_000, 15_000_000, 60_000));
        assertTrue(RoundVideoBitratePolicy.fallback(60_000, 0) <= 1_200_000);
        assertTrue(RoundVideoBitratePolicy.fallback(60_000, 1)
                < RoundVideoBitratePolicy.fallback(60_000, 0));
    }
}
