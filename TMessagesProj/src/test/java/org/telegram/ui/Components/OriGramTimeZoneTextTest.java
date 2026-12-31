package org.telegram.ui.Components;

import org.junit.Test;
import java.util.Calendar;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class OriGramTimeZoneTextTest {
    @Test public void explicitOffsets() {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(2026, Calendar.DECEMBER, 31, 12, 0, 0);
        long now = utc.getTimeInMillis();
        utc.set(Calendar.HOUR_OF_DAY, 15);
        assertEquals(utc.getTimeInMillis(), OriGramTimeZoneText.find("18:00 UTC+3").get(0).instant(now));
    }
    @Test public void rejectsUnknownOrAmbiguousZones() {
        assertTrue(OriGramTimeZoneText.find("18:00, 13:15 CST, 15:00 UTC+15").isEmpty());
        assertTrue(OriGramTimeZoneText.find("12:00 Fake/Zone").isEmpty());
    }
}
