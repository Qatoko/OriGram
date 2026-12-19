package org.telegram.ui.minigames;
import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsGuideScriptTest {
    @Test public void dayBriefingsHaveDistinctPagesAndVictoryLines() {
        for(CvsStoryLevel level:CvsStoryLevel.values()) {
            assertTrue(CvsGuideScript.pageCount(level)>=2);
            assertNotNull(CvsGuideScript.page(level,0));
            assertNull(CvsGuideScript.page(level,-1));
            assertNull(CvsGuideScript.page(level,CvsGuideScript.pageCount(level)));
            assertNotNull(CvsGuideScript.victory(level));
        }
    }
    @Test public void onlyUncompletedAvailableLevelIsBriefed() {
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS);
        assertTrue(CvsGuideScript.shouldBrief(CvsStoryLevel.DAY_1,p));
        assertFalse(CvsGuideScript.shouldBrief(CvsStoryLevel.DAY_2,p));
        p=p.complete(1,25,Collections.singletonMap("BLOGGER","cat:1"));
        assertFalse(CvsGuideScript.shouldBrief(CvsStoryLevel.DAY_1,p));
        assertTrue(CvsGuideScript.shouldBrief(CvsStoryLevel.DAY_2,p));
        assertFalse(CvsGuideScript.shouldBrief(CvsStoryLevel.DAY_1,CvsCampaignProgress.empty(CvsCampaign.BOTS)));
    }
}
