package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsCampaignStopsTest {
    @Test public void visibleRouteHasFiftyStopsAndUnnumberedEndless(){
        int n=0;
        for(CvsStoryLevel level:CvsStoryLevel.values()){
            assertEquals(++n,CvsCampaignStops.displayNumber(level.number));
            if(CvsCampaignStops.after(level.number)>1)n++;
        }
        assertEquals(50,n);assertEquals(1,CvsCampaignStops.after(46));
        assertFalse(CvsCampaignStops.available(1,CvsCampaignProgress.empty(CvsCampaign.CHATS)));
        CvsCampaignProgress p=new CvsCampaignProgress(CvsCampaign.CHATS,6,0,java.util.Collections.emptyMap());
        assertTrue(CvsCampaignStops.available(2,p));assertFalse(CvsCampaignStops.available(3,p));
    }
}
