package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.HashSet;
import java.util.Random;
import static org.junit.Assert.*;

public class CvsRosterSamplerTest {
    @Test public void sampleIsBoundedUniqueAndReproducible() {
        CvsRosterSampler<Integer> a = new CvsRosterSampler<>(12, new Random(42));
        CvsRosterSampler<Integer> b = new CvsRosterSampler<>(12, new Random(42));
        for (int i = 0; i < 1000; i++) { a.offer(i); b.offer(i); }
        assertEquals(12, a.items().size());
        assertEquals(12, new HashSet<>(a.items()).size());
        assertEquals(a.items(), b.items());
        assertTrue(a.items().stream().anyMatch(i -> i >= 12));
    }
    @Test public void retainsSmallPool() {
        CvsRosterSampler<Integer> s = new CvsRosterSampler<>(12, new Random(1));
        s.offer(1); s.offer(2);
        assertEquals(java.util.Arrays.asList(1, 2), s.items());
    }
}
