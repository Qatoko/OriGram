package org.telegram.ui.minigames;

import java.util.Collections;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.ui.minigames.CvsCampaign.*;
import static org.telegram.ui.minigames.CvsBattleModel.Kind.*;
import static org.telegram.ui.minigames.CvsLoot.Tier.*;

public class CvsLootTest {
    @Test public void stableOddsAndRewardBands(){
        Random rng=new Random(81025);
        int[] odds={5,12,25,60,100},floor={1,1,3,5,15},ceiling={1,3,5,10,30};
        for(CvsLoot.Tier tier:CvsLoot.Tier.values()){
            int hits=0,min=100,max=0;
            for(int i=0;i<100000;i++){
                int n=tier.roll(rng);
                if(n==0)continue;
                hits++;min=Math.min(n,min);max=Math.max(n,max);
            }
            int i=tier.ordinal();
            assertEquals(odds[i]*1000,hits,500);
            assertEquals(floor[i],min);assertEquals(ceiling[i],max);
        }
        assertEquals(ORDINARY,CvsLoot.tier(WRITER));
        assertEquals(SPECIAL,CvsLoot.tier(MODERATOR));
        assertEquals(HEAVY,CvsLoot.tier(ADMIN));
    }
    @Test public void arrivalPauseReplayAndFirstWin(){
        CvsCampaignProgress initial=CvsCampaignProgress.empty(CHATS);
        CvsLoot loot=new CvsLoot(initial,1);
        loot.defeat(12,BOSS,1.5f,4);
        int n=loot.drops[12].amount;
        loot.defeat(12,BOSS,2.5f,1);
        assertEquals(n,loot.drops[12].amount);
        assertEquals(1.5f,loot.drops[12].lane,0);
        assertFalse(loot.step(.55f));assertEquals(0,loot.balance);
        CvsCampaignProgress pause=loot.settle(initial);
        assertEquals(n,pause.balance);
        assertTrue(loot.step(.8f));assertFalse(loot.flying());assertEquals(n,loot.balance);
        assertFalse(loot.step(2));assertSame(pause,loot.settle(pause));
        CvsCampaignProgress win=pause.complete(1,100,Collections.singletonMap("WRITER","cat:1"));
        assertSame(win,win.complete(1,100,Collections.emptyMap()));
        assertEquals(n+100,win.balance);
        CvsCampaignProgress buy=win.buy(CvsUpgrade.RESERVE,0).reroll("WRITER","cat:2");
        assertEquals(n+75,buy.balance);
        CvsLoot replay=new CvsLoot(buy,1);
        replay.defeat(12,BOSS,0,0);assertFalse(replay.flying());
        assertSame(buy,replay.settle(buy));
        assertEquals(1,buy.rank(CvsUpgrade.RESERVE));
        assertNull(loot.settle(CvsCampaignProgress.empty(BOTS)));
    }
    @Test public void onlyScheduledKillsAndOneBoss(){
        CvsCampaignProgress p=new CvsCampaignProgress(CHATS,5,25,Collections.emptyMap());
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{WRITER});
        b.enableStory(CvsStoryLevel.DAY_6,CvsBattleUpgrades.from(p));
        assertTrue(b.spawnEnemy(0));b.hurt(b.enemies[0][0],9999,false);
        assertSame(p,b.loot.settle(p));
        assertTrue(b.spawnScheduled(1,CvsBattleModel.EnemyKind.SPAM,20));
        b.hurt(b.enemies[1][0],9999,false);
        assertTrue(b.startBoss());
        for(int r=0;r<5;r++)b.hurt(b.enemies[r][CvsBattleModel.BOSS_SLOT],99999,false);
        CvsCampaignProgress saved=b.loot.settle(p);
        assertEquals((1L<<20)|(1L<<CvsLoot.BOSS),saved.claims.get(6).longValue());
        assertEquals(25+b.loot.drops[20].amount+b.loot.drops[CvsLoot.BOSS].amount,saved.balance);
        assertTrue(b.loot.drops[CvsLoot.BOSS].amount>=15);
        CvsLoot retry=new CvsLoot(saved,6);
        retry.defeat(20,BOSS,0,0);assertFalse(retry.flying());
    }
    @Test public void fourSeparateResources(){
        assertEquals(Resource.STARS,CHATS.resource());assertEquals(Resource.WIFI,BOTS.resource());
        assertEquals("batteries",CHATS.wallet());assertEquals("eyes",BOTS.wallet());
        CvsCampaignProgress p=new CvsCampaignProgress(BOTS,1,700,Collections.emptyMap());
        CvsRaid b=new CvsRaid(1,p);
        assertEquals(90,b.wifi);assertTrue(b.deploy(0,0));assertEquals(70,b.wifi);
        CvsRaid.Guard g=b.guards[0][1];g.hp=1;
        b.bots[1].x=CvsRaid.position(1)-.2f;
        b.step(.01f);
        CvsCampaignProgress next=b.loot.settle(p);
        assertEquals(1L,next.claims.get(1).longValue());
        assertEquals(700+b.loot.drops[0].amount,next.balance);
        assertEquals(70,b.wifi);
        assertNull(next.buy(CvsUpgrade.RESERVE,0));
        assertSame(next,b.loot.settle(next));
        assertEquals(90,new CvsRaid(1,next).wifi);
        assertTrue(CvsLoadout.effects(null,null,1).contains(CvsSoundCue.EYE));
        assertFalse(CvsLoadout.effects(null,null,1).contains(CvsSoundCue.BATTERY));
        assertFalse(CvsLoadout.effects(new CvsLevel(),new CvsBattleModel.Kind[]{WRITER}).contains(CvsSoundCue.BATTERY));
    }
}
