package org.telegram.ui.minigames;
import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsStoryLevelTest {
    @Test public void campaignExtendsAfterTutorialWithinStableLootSlots(){
        assertEquals(2,new CvsLevel(CvsStoryLevel.DAY_1).waveCount());
        assertEquals(2,new CvsLevel(CvsStoryLevel.DAY_2).waveCount());
        assertEquals(4,new CvsLevel(CvsStoryLevel.DAY_3).waveCount());
        assertEquals(5,new CvsLevel(CvsStoryLevel.DAY_6).waveCount());
        assertEquals(6,new CvsLevel(CvsStoryLevel.FINAL_10).waveCount());
        for(CvsStoryLevel story:CvsStoryLevel.values()){
            CvsLevel level=new CvsLevel(story);
            assertTrue(level.waveCount()*10<=CvsLoot.BOSS);
            for(int w=0;w<level.waveCount();w++){
                int count=level.encounterCount(w);
                assertTrue(count>0&&count<=10);
                for(int i=0;i<count;i++){
                    assertTrue(w*10+i<CvsLoot.BOSS);
                    assertTrue((story.mask&(1<<level.encounterLane(w,i)))!=0);
                }
            }
        }
    }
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
    @Test public void daySixRequiresMinAndAllDayLevelsArePlayable() {
        for(CvsStoryLevel story:CvsStoryLevel.values()) {
            assertTrue(story.playable);
            assertEquals(story==CvsStoryLevel.DAY_6||story==CvsStoryLevel.FINAL_10,new CvsLevel(story).requiresBoss);
        }
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_6);
        for(int i=0;i<36000 && b.running();i++) {
            b.step(1f/60);
            for(CvsBattleModel.Enemy[] row:b.enemies)for(CvsBattleModel.Enemy e:row)
                if(CvsBattleModel.alive(e))b.hurt(e,2000,false);
        }
        assertTrue(b.level.bossStarted);
        assertTrue(b.boss.defeated);
        assertEquals(CvsLevel.Result.WON,b.level.result);
    }
    @Test public void giantDeploysOnlyOnceAndOnlyWhileAlive() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_4);
        assertTrue(b.spawnEnemy(2,CvsBattleModel.EnemyKind.GIANT));
        CvsBattleModel.Enemy e=b.enemies[2][0];
        b.hurt(e,400,false);
        b.step(1f/60);
        assertEquals(0,e.summoned);
        b.hurt(e,(int)e.hp-e.maxHp/2,false);
        for(int i=0;i<120;i++)b.step(1f/60);
        assertEquals(1,e.summoned);
        int bots=0;
        for(CvsBattleModel.Enemy other:b.enemies[2])
            if(CvsBattleModel.alive(other) && other.kind==CvsBattleModel.EnemyKind.SPAM)bots++;
        assertEquals(1,bots);
        assertTrue(e.kind.strikeTime()>.35f);
    }
    @Test public void finiteLevelsClearWithoutBoss() {
        for(CvsStoryLevel story:new CvsStoryLevel[]{CvsStoryLevel.DAY_1,CvsStoryLevel.DAY_2,CvsStoryLevel.DAY_3,CvsStoryLevel.DAY_4,CvsStoryLevel.DAY_5}) {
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
