package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsMapProgressTest {
    @Test public void routeMatchesUnlocksAndCompletedLevels(){
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS);
        CvsStoryLevel[] levels=CvsStoryLevel.values();
        for(int completed=0;completed<=levels.length;completed++){
            for(CvsStoryLevel l:levels){
                assertEquals(l.number<=completed?CvsMapProgress.State.COMPLETE:
                    l.number==completed+1?CvsMapProgress.State.NEXT:CvsMapProgress.State.LOCKED,
                    CvsMapProgress.state(l,p));
            }
            for(int i=0;i<levels.length-1;i++)
                assertEquals(i<completed,CvsMapProgress.connected(levels[i],levels[i+1],p));
            if(completed<levels.length)p=p.complete(completed+1,0,Collections.emptyMap());
        }
    }
    @Test public void botCampaignAndMissingProgressNeverUnlockChatMap(){
        assertEquals(CvsMapProgress.State.LOCKED,CvsMapProgress.state(CvsStoryLevel.DAY_1,null));
        assertEquals(CvsMapProgress.State.LOCKED,CvsMapProgress.state(CvsStoryLevel.DAY_1,CvsCampaignProgress.empty(CvsCampaign.BOTS)));
    }
}
