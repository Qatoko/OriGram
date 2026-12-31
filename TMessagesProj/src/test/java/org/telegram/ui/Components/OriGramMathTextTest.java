package org.telegram.ui.Components;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramMathTextTest {
    @Test public void expressionsUseComposerParser() {
        assertEquals("500", OriGramMathText.find("Цена: 125 × 4").get(0).result);
        assertEquals("14", OriGramMathText.find("2 + 3 * 4").get(0).result);
        assertEquals("21", OriGramMathText.find("(3 + 4) × 3").get(0).result);
    }
    @Test public void ignoresAmbiguousTokensAndInvalidArithmetic() {
        assertTrue(OriGramMathText.find("31.12.2026, 12:45, 2025-2026, 1/2").isEmpty());
        assertTrue(OriGramMathText.find("100 / 0").isEmpty());
        assertTrue(OriGramMathText.find("12345").isEmpty());
    }
}
