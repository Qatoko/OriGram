package org.telegram.messenger;

import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;

public class OriGramCurrencyTextTest {
    @Test public void amounts() {
        assertEquals(3, OriGramCurrencyText.find("Цена: 1 250,50 ₽, $12.30 и 1,000 EUR").size());
        assertEquals(new BigDecimal("1250.50"), OriGramCurrencyText.find("1 250,50 ₽").get(0).amount);
        assertEquals(new BigDecimal("1000"), OriGramCurrencyText.find("1,000 EUR").get(0).amount);
        assertEquals("KZT", OriGramCurrencyText.find("500 ₸").get(0).code);
    }
    @Test public void ignoresBareAndAmbiguousNumbers() {
        assertTrue(OriGramCurrencyText.find("12345 / 12:45 / ¥500").isEmpty());
        assertTrue(OriGramCurrencyText.find("abc123USD").isEmpty());
    }
}
