package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsCampaignTest {
    @Test public void stableIndependentIds() {
        assertEquals(2,CvsCampaign.values().length);
        assertSame(CvsCampaign.CHATS,CvsCampaign.fromId("chats"));
        assertSame(CvsCampaign.BOTS,CvsCampaign.fromId("bots"));
        assertNull(CvsCampaign.fromId(null));
        assertNull(CvsCampaign.fromId("unknown"));
        assertNotEquals(CvsCampaign.CHATS.guide,CvsCampaign.BOTS.guide);
    }
}
