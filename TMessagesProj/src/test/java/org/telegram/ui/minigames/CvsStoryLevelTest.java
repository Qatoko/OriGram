package org.telegram.ui.minigames;
import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsStoryLevelTest {
    @Test public void initialAccessAndRewardOrder() {
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS);
        assertTrue(CvsStoryLevel.DAY_1.available(p));
        assertFalse(CvsStoryLevel.DAY_2.available(p));
        assertFalse(CvsStoryLevel.DAY_1.includesClass("BLOGGER"));
        p=p.complete(1,25,Collections.singletonMap("BLOGGER","cat:1"));
        assertTrue(CvsStoryLevel.DAY_2.available(p));
        assertTrue(CvsStoryLevel.DAY_2.includesClass("BLOGGER"));
        assertFalse(CvsStoryLevel.DAY_2.includesClass("ADMIN"));
        assertFalse(CvsStoryLevel.DAY_4.available(p));
        assertFalse(CvsStoryLevel.DAY_1.available(CvsCampaignProgress.empty(CvsCampaign.BOTS)));
    }
    @Test public void inactiveLanesCannotSpawnOrPlaceAndSkyUsesCenter() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        assertEquals(4,b.activeMask());assertEquals(150,b.balance);
        assertFalse(b.place(1,1,0));assertFalse(b.spawnEnemy(0));
        assertTrue(b.place(2,1,0));assertFalse(b.startBoss());
        for(int i=0;i<180;i++)b.step(1f/60);
        boolean found=false;
        for(CvsBattleModel.Star star:b.stars)if(star.active){found=true;assertEquals(2,(int)star.row);}
        assertTrue(found);
    }
    @Test public void finiteLevelsClearWithoutBoss() {
        for(CvsStoryLevel story:new CvsStoryLevel[]{CvsStoryLevel.DAY_1,CvsStoryLevel.DAY_2,CvsStoryLevel.DAY_3}) {
            CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
            b.enableStory(story);
            for(int i=0;i<18000 && b.running();i++) {
                b.step(1f/60);
                for(CvsBattleModel.Enemy[] row:b.enemies)for(CvsBattleModel.Enemy e:row)
                    if(CvsBattleModel.alive(e))b.hurt(e,2000,false);
            }
            assertEquals(CvsLevel.Result.WON,b.level.result);
            assertFalse(b.level.bossStarted);
            assertEquals(b.level.waveCount(),b.level.cleared);
        }
    }
}
