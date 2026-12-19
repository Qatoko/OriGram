package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.ui.minigames.CvsBattleModel.Kind.*;

public class CvsChapterTest {
    private static CvsBattleModel model(CvsStoryLevel story){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{WRITER,BLOGGER,VOICE,MODERATOR});
        b.enableStory(story);
        return b;
    }
    @Test public void toolsRespectFieldAndEconomy(){
        CvsBattleModel b=model(CvsStoryLevel.NIGHT_1);
        assertTrue(b.place(1,1,0));assertTrue(b.defenders[1][1].asleep);
        int before=b.balance;
        assertTrue(b.interact(1,1));assertFalse(b.interact(1,1));assertEquals(before-25,b.balance);
        assertTrue(b.place(2,2,2));assertFalse(b.defenders[2][2].asleep);
        b=model(CvsStoryLevel.FOG_1);
        assertTrue(b.obscured(0,7));assertTrue(b.interact(0,7));assertFalse(b.obscured(0,7));
        assertFalse(b.interact(1,7));
        for(int i=0;i<490;i++)b.step(1f/60);
        assertTrue(b.obscured(0,7));assertTrue(b.place(0,0,3));assertFalse(b.obscured(0,7));
        b=model(CvsStoryLevel.WATER_1);
        assertFalse(b.place(2,0,0));assertTrue(b.interact(2,0));assertTrue(b.place(2,0,0));
        assertTrue(b.remove(2,0));assertTrue(b.defenders[2][0].platform);
    }
    @Test public void routeTerminatesAndReachesFinalBoss(){
        int n=0;
        for(CvsStoryLevel level:CvsStoryLevel.values()){
            assertEquals(++n,level.number);
            CvsBattleModel b=model(level);
            for(int i=0;i<36000&&b.running();i++){
                b.step(1f/60);
                for(CvsBattleModel.Enemy[] lane:b.enemies)for(CvsBattleModel.Enemy e:lane)
                    if(CvsBattleModel.alive(e))b.hurt(e,3000,false);
            }
            assertEquals(level.name(),CvsLevel.Result.WON,b.level.result);
            assertEquals(level==CvsStoryLevel.FINAL_10,b.boss.finalBoss);
        }
    }
    @Test public void upgradedEnemiesStillDieToSweep(){
        CvsBattleModel b=model(CvsStoryLevel.FINAL_10);
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.GIANT));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        assertTrue(e.hp>e.kind.hp);
        e.x=0;
        for(int i=0;i<60;i++)b.step(1f/60);
        assertFalse(CvsBattleModel.alive(e));assertEquals(0,b.breaches);
    }
    @Test public void independentCastsAndFootprints(){
        CvsBattleModel b=model(CvsStoryLevel.FINAL_10);
        for(CvsAbilityState state:b.powers){
            state.configure(3);
            for(int i=0;i<400;i++)state.step(.1f);
        }
        assertTrue(b.place(0,0,0));
        b.power=1;
        assertTrue(b.activateThrottle(0,9));assertEquals(8,b.defenders[0][0].boost,0);
        b.power=2;assertFalse(b.activateThrottle(1,1));
        assertTrue(b.activateThrottle(0,2));assertEquals(8,b.defenders[0][0].shield,0);
        b.power=3;assertTrue(b.spawnEnemy(1));
        b.enemies[1][0].x=4.5f;
        assertFalse(b.activateThrottle(3,5));assertTrue(b.activateThrottle(3,4));
        b.step(.05f);assertEquals(4.5f,b.enemies[1][0].x,0);
        assertTrue(b.throttle.ready());
    }
    @Test public void diverSurfacesOnContactEvenBeforeMidfield(){
        CvsBattleModel b=model(CvsStoryLevel.WATER_1);
        assertTrue(b.interact(2,7));assertTrue(b.place(2,7,0));
        assertTrue(b.spawnEnemy(2,CvsBattleModel.EnemyKind.GHOST));
        CvsBattleModel.Enemy ghost=b.enemies[2][0];
        ghost.x=8.05f;
        b.step(1f/60);assertEquals(7,ghost.target);
        b.step(1f/60);assertFalse(ghost.phased);
    }
}
